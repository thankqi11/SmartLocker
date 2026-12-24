"""Build a staging project for the hosted PostgreSQL edition. No existing SQL Server files are changed."""
import re
import shutil
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
BUILD = ROOT / "target/cloud-build"
BUNDLE = ROOT / "target/cloud-upload"
JAVA = BUILD / "src/main/java/vn/smartlocker"
RES = BUILD / "src/main/resources"

def read(f):
    return f.read_text(encoding="utf-8")

def write(f, data):
    f.parent.mkdir(exist_ok=True, parents=True)
    f.write_text(data, encoding="utf-8", newline="\n")

def change(f, before, after):
    text = read(f)
    if before not in text:
        raise ValueError(f"Review cloud adaptation in {f.name}: {before[:60]}")
    write(f, text.replace(before, after))

def prepare():
    for path in (ROOT / "src/main").rglob("*"):
        if path.is_file() and path.suffix in (".css",".js",".java",".tag",".jsp",".jspf",".xml",".json",".txt",".woff2",".png",".svg",".ico",".webp"):
            dest = BUILD / path.relative_to(ROOT)
            dest.parent.mkdir(exist_ok=True, parents=True)
            shutil.copyfile(path,dest)
    write(BUILD / "pom.xml", read(ROOT / "pom.xml").replace("</dependencies>", """
        <dependency><groupId>org.postgresql</groupId><artifactId>postgresql</artifactId><scope>runtime</scope></dependency>
        <dependency><groupId>org.springframework.session</groupId><artifactId>spring-session-jdbc</artifactId></dependency>
    </dependencies>"""))
    for name in ("CloudDatabase.java", "ShortLivedStore.java"):
        shutil.copyfile(HERE / name, JAVA / "config" / name)
    shutil.copyfile(HERE / "schema-postgres.sql", RES / "schema-postgres.sql")
    properties = [s for s in read(ROOT/"src/main/resources/application.properties").splitlines()
                  if not s.startswith(("spring.datasource.", "spring.sql.init.", "smartlocker.public-url="))]
    write(RES / "application.properties", "\n".join(properties) + """
spring.sql.init.mode=never
spring.session.jdbc.initialize-schema=never
spring.session.timeout=30m
spring.session.jdbc.cleanup-cron=0 */30 * * * *
smartlocker.public-url=
spring.main.lazy-initialization=true
server.forward-headers-strategy=framework
spring.jmx.enabled=false
""")
    for f in JAVA.rglob("*.java"):
        code=read(f).replace("INSERT dbo.", "INSERT INTO dbo.").replace(" END AS bit)", " END AS boolean)")
        code=re.sub(r'OUTPUT (?:inserted|INSERTED)\.(\w+)\s+(VALUES\s*\([^\n]*\))',r'\2 RETURNING \1',code)
        code=code.replace("payment.purpose() != PaymentType.OVERDUE,", "payment.purpose() != PaymentType.OVERDUE ? 1 : 0,")
        code=code.replace("?=1","?=TRUE").replace("? = 1","? = TRUE")
        code=re.sub(r'(record (?:Slot|Quote|Credentials|Ticket|Preview|ExtensionAccess|Locker)\([^)]*\))\s*\{',r'\1 implements java.io.Serializable {',code)
        write(f,code)
    f=JAVA/"dao/LockerDao.java"
    change(f,'FROM dbo.Lockers l WITH (UPDLOCK, ROWLOCK) "\n                + JOINS + " WHERE l.locker_id = ?"','FROM dbo.Lockers l "\n                + JOINS + " WHERE l.locker_id = ? FOR UPDATE OF l"')
    f=JAVA/"dao/BookingDao.java"
    change(f,"CROSS APPLY (SELECT TOP 1","CROSS JOIN LATERAL (SELECT")
    change(f,"ORDER BY log_id DESC) e","ORDER BY log_id DESC LIMIT 1) e")
    change(f,"SELECT TOP 1 detail","SELECT detail")
    change(f,"'READY_AGAIN') ORDER BY log_id DESC","'READY_AGAIN') ORDER BY log_id DESC LIMIT 1")
    f=JAVA/"config/BootstrapData.java"
    change(f,"        seedType(\"S\"",'''        db.execute("SELECT pg_advisory_xact_lock(760102)");
        if (Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM dbo.Areas)", Boolean.class))) return;
        seedType("S"''')
    change(f,"WITH (UPDLOCK, HOLDLOCK) WHERE area_id = ?","WHERE area_id = ? FOR UPDATE")
    change(f,"IF NOT EXISTS (SELECT 1 FROM dbo.LockerTypes WHERE type_name = ?)","")
    change(f,'VALUES (?, ?, ?, ?)\n                """, name, name, description','VALUES (?, ?, ?, ?) ON CONFLICT(type_name) DO NOTHING\n                """, name, description')
    f=JAVA/"service/RentalAlerts.java"
    change(f,"IF NOT EXISTS (SELECT 1 FROM dbo.RentalAlerts WITH (UPDLOCK,HOLDLOCK) WHERE booking_id=?)","")
    change(f,'INSERT INTO dbo.RentalAlerts(booking_id) VALUES(?)\n                """, id, id','INSERT INTO dbo.RentalAlerts(booking_id) VALUES(?) ON CONFLICT DO NOTHING\n                """, id')
    change(f,"DELETE r FROM dbo.RentalAlerts r JOIN dbo.Bookings b ON r.booking_id=b.booking_id\n                        WHERE b.status NOT IN ('CONFIRMED','OPENED') OR b.end_time<=?",
             "DELETE FROM dbo.RentalAlerts r USING dbo.Bookings b WHERE r.booking_id=b.booking_id AND (b.status NOT IN ('CONFIRMED','OPENED') OR b.end_time<=?)")
    change(f,"OUTER APPLY (","LEFT JOIN LATERAL (")
    change(f,"SELECT TOP 1 log_id,detail","SELECT log_id,detail")
    change(f,"ORDER BY log_id DESC) e WHERE","ORDER BY log_id DESC LIMIT 1) e ON TRUE WHERE")
    f=JAVA/"controller/GuestController.java"
    change(f,"private final Map<UUID, Ticket> invites = new ConcurrentHashMap<>();",
             "private final vn.smartlocker.config.ShortLivedStore.Items<Ticket> invites;")
    change(f,'LockerDao lockers, CodeView codes) {','LockerDao lockers, CodeView codes, vn.smartlocker.config.ShortLivedStore store) {\n        this.invites = store.items("invite", Ticket.class);')
    change(f,"invites.values().removeIf(t -> !Instant.now().isBefore(t.until()));","invites.purge();")
    f=JAVA/"service/BookingService.java"
    change(f,"private final java.util.concurrent.ConcurrentMap<Integer,OneTime> otps = new java.util.concurrent.ConcurrentHashMap<>();","private final vn.smartlocker.config.ShortLivedStore.Items<OneTime> otps;")
    change(f,'AppTime time, PasswordEncoder encoder) {','AppTime time, PasswordEncoder encoder, vn.smartlocker.config.ShortLivedStore store) {\n        this.otps = store.items("otp", OneTime.class);')
    change(f,"otps.values().removeIf(item -> !now.isBefore(item.until()));","otps.purge();")
    # Persist the Web Push key across cold starts and concurrent instances.
    f=JAVA/"service/WebPush.java"
    change(f,"public WebPush(ObjectMapper json,", "public WebPush(org.springframework.jdbc.core.JdbcTemplate db, ObjectMapper json,")
    change(f,'var privateKey = (ECPrivateKey)Utils.loadPrivateKey(Files.readString(key).strip());','''db.update("INSERT INTO dbo.push_config(id, key_data) VALUES (1, ?) ON CONFLICT DO NOTHING", Files.readString(key).strip());
            var privateKey = (ECPrivateKey)Utils.loadPrivateKey(db.queryForObject("SELECT key_data FROM dbo.push_config WHERE id=1", String.class));''')
    # The free gateway quota is optional. Without OIDC, return the verified guide directly.
    f=JAVA/"service/ChatService.java"
    change(f,'this.endpoint = base.isBlank() ? null : URI.create(base + "/v1/chat/completions");','''this.endpoint = "true".equals(System.getenv("SMARTLOCKER_FREE_AI"))
                ? URI.create("https://ai-gateway.vercel.sh/v1/chat/completions") : null;''')
    change(f,'"model", "smartlocker"','"model", "openai/gpt-4.1-mini"')
    change(f,'        var request = HttpRequest.newBuilder(endpoint)', '''        var token = System.getenv("VERCEL_OIDC_TOKEN");
        if (token == null || token.isBlank()) return "";
        var request = HttpRequest.newBuilder(endpoint).header("Authorization", "Bearer " + token)''')
    # Cross-replica refresh when a WebSocket client is connected to a different instance.
    f=RES/"static/js/live.js"
    change(f,'    connect();\n})();','''    setInterval(() => { if (active && !document.hidden) schedule(); }, 30000);
    connect();
})();''')
    f=BUILD/"src/main/webapp/WEB-INF/tags/layout.tag"
    change(f,'    <jsp:doBody />','''    <c:if test="'''+ '$' + '''{empty viewer and empty pageHeading and section ne 'terminal'}">
        <p class="muted mb-2">Bản thực hành · Dùng thông tin thử nghiệm. Không chuyển tiền thật.</p>
    </c:if>
    <jsp:doBody />''')
    BUNDLE.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(HERE/"Dockerfile",BUNDLE/"Dockerfile")
    print("Maven project:",BUILD)
    print("Upload ONLY the Dockerfile and packaged WAR from", BUNDLE)

if __name__=="__main__":
    prepare()

