package vn.smartlocker.tests;

import java.nio.file.Files;
import java.nio.file.Path;
import org.testng.TestNG;

/** Eclipse: Run As > Java Application khi không dùng plugin TestNG. */
public final class RunSuite {
    public static void main(String[] args) {
        if (!Files.isRegularFile(Path.of("testng.xml"))) {
            throw new IllegalStateException("Chọn thư mục làm việc là smartlocker-testng, nơi chứa testng.xml");
        }
        TestNG suite = new TestNG();
        suite.setTestSuites(java.util.List.of("testng.xml"));
        suite.setOutputDirectory("test-output");
        suite.run();
        System.out.println("Báo cáo TestNG: " + Path.of("test-output", "emailable-report.html").toAbsolutePath());
        System.exit(suite.getStatus());
    }

    private RunSuite() {}
}
