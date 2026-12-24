package vn.smartlocker.tests;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Vòng đời của một bản thử độc lập. Không kết nối tới dịch vụ đang chạy của người dùng. */
final class TestEnvironment implements AutoCloseable {
    static final String DAY = "2026-12-16";
    private final Path root = Path.of("").toAbsolutePath().normalize();
    private final Path fixture = root.resolve("fixture");
    private final String project = "smartlocker-testng-" + UUID.randomUUID().toString().substring(0, 12);
    private final Path work = root.resolve("target").resolve(project);
    private final Path isolated = work.resolve("isolated.war");
    private final Path emptyEnv = work.resolve("empty.env");
    final Path evidence = work.resolve("minh-chung");
    final String password = "Test!7a" + UUID.randomUUID();
    private final String dbPassword = "Db!5m" + UUID.randomUUID();
    private boolean started;
    private Map<String,String> variables;
    private Thread shutdown;
    String base;

    private Path input(String key, String file, String fallback) throws IOException {
        String specified = System.getProperty(key);
        Path bundled = fixture.resolve("app").resolve(file);
        Path path = specified != null ? Path.of(specified) :
                Files.isRegularFile(bundled) ? bundled : root.resolve("..").resolve(fallback);
        if (!Files.isRegularFile(path))
            throw new IOException("Thiếu " + path + ". Xem README.md hoặc đặt -D" + key + "=...");
        return path.toRealPath();
    }

    private String jdk(String tool) {
        String name = System.getProperty("os.name").startsWith("Windows") ? tool + ".exe" : tool;
        return Path.of(System.getProperty("java.home"), "bin", name).toString();
    }

    private String docker() {
        if (System.getProperty("docker.bin") != null) return System.getProperty("docker.bin");
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) {
            Path exe = Path.of(local, "Programs", "DockerDesktop", "resources", "bin", "docker.exe");
            if (Files.isRegularFile(exe)) return exe.toString();
        }
        return "docker";
    }

    private String run(List<String> cmd, Path stdin) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(work.toFile()).redirectErrorStream(true);
        pb.environment().keySet().removeIf(k -> k.startsWith("COMPOSE_"));
        pb.environment().putAll(variables);
        if (stdin != null) pb.redirectInput(stdin.toFile());
        Path log = Files.createTempFile(work, "command-", ".log");
        Process p = pb.redirectOutput(log.toFile()).start();
        try {
            if (!p.waitFor(240, TimeUnit.SECONDS)) throw new IOException("Quá thời gian chạy " + cmd.get(0));
            String result = Files.readString(log, UTF_8);
            if (p.exitValue() != 0) throw new IOException(cmd.get(0) + " (exit " + p.exitValue() + ")\n"
                    + result.replace(password, "***").replace(dbPassword, "***"));
            return result.strip();
        } finally {
            if (p.isAlive()) p.destroyForcibly();
            Files.deleteIfExists(log);
        }
    }

    private String compose(Path stdin, String... args) throws Exception {
        var cmd = new ArrayList<>(List.of(docker(), "compose", "--env-file", emptyEnv.toString(),
                "-p", project, "-f", fixture.resolve("compose-test.yaml").toString()));
        cmd.addAll(List.of(args));
        return run(cmd, stdin);
    }

    void sql(String file) throws Exception {
        String output = compose(fixture.resolve(file), "exec","-T","db","sh","-ec",
                "SQLCMDPASSWORD=\"$MSSQL_SA_PASSWORD\" /opt/mssql-tools18/bin/sqlcmd "
                + "-S localhost -U sa -C -I -b -f 65001 -W -s '|' -d SmartLocker");
        if ("verify.sql".equals(file)) Files.writeString(evidence.resolve("sql-results.txt"), output + "\n");
    }

    void start() throws Exception {
        Files.createDirectories(evidence);
        Files.createFile(emptyEnv);
        System.out.println("Minh chứng: " + evidence);
        Path war = input("smartlocker.war", "smartlocker.war", "target/smartlocker.war");
        Path schema = input("smartlocker.schema", "create-database.sql", "database/create-database.sql");
        variables = Map.of("SL_TEST_WAR", isolated.toString().replace('\\','/'),
                "SL_TEST_SCHEMA", schema.toString().replace('\\','/'), "SL_TEST_DAY", DAY,
                "SL_TEST_LOGIN", password, "SL_TEST_DB", dbPassword);
        // Chỉ biên dịch bộ hỗ trợ vào bản sao dùng một lần, không thay đổi WAR nguồn.
        Files.copy(war, isolated);
        run(List.of(jdk("jar"), "xf", "isolated.war", "WEB-INF/classes", "WEB-INF/lib"), null);
        run(List.of(jdk("javac"), "-encoding","UTF-8", "-parameters","-proc:none",
                "-cp", "WEB-INF/classes" + java.io.File.pathSeparator + "WEB-INF/lib/*",
                "-d","WEB-INF/classes",work.relativize(fixture.resolve("TestStand.java")).toString()), null);
        run(List.of(jdk("jar"),"uf","isolated.war","WEB-INF/classes/vn/smartlocker/selenium"), null);
        shutdown = new Thread(() -> {
            try { stop(); } catch (Exception ex) { System.err.println("Kiểm tra Docker project " + project); }
        });
        Runtime.getRuntime().addShutdownHook(shutdown);
        started = true;
        System.out.println("Khởi động Docker Compose " + project);
        compose(null, "up","-d","app");
        String endpoint = compose(null, "port","app","8080").lines()
                .filter(line -> line.matches("127\\.0\\.0\\.1:[0-9]+")).findFirst().orElseThrow();
        base = "http://" + endpoint + "/smartlocker";
        var request = HttpRequest.newBuilder(URI.create(base + "/login")).timeout(Duration.ofSeconds(4)).build();
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()) {
            long limit = System.nanoTime() + Duration.ofSeconds(110).toNanos();
            while (System.nanoTime() < limit) {
                HttpResponse<String> reply;
                try {
                    reply = client.send(request, HttpResponse.BodyHandlers.ofString());
                } catch (IOException pending) {
                    Thread.sleep(1000);
                    continue;
                }
                if (reply.statusCode() == 200 && reply.body().contains("data-login")) {
                    sql("prepare.sql");
                    return;
                }
                Thread.sleep(1000);
            }
        }
        throw new IOException("Trang đăng nhập chưa sẵn sàng sau 110 giây");
    }

    private synchronized void stop() throws Exception {
        if (started) {
            compose(null, "down","--timeout","12");
            started = false;
        }
    }

    @Override public void close() throws Exception {
        stop();
        if (shutdown != null) Runtime.getRuntime().removeShutdownHook(shutdown);
        // Chỉ dọn các tệp đã giải nén trong vùng tạm của lần chạy này.
        if (!work.getParent().equals(root.resolve("target")) || !work.endsWith(project)) return;
        Files.deleteIfExists(isolated);
        Files.deleteIfExists(emptyEnv);
        Path web = work.resolve("WEB-INF");
        if (Files.isDirectory(web)) {
            try (var files = Files.walk(web)) {
                for (var f : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(f);
            }
        }
    }
}
