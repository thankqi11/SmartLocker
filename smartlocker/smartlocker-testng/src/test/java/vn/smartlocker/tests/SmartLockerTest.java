package vn.smartlocker.tests;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.*;
import org.testng.*;
import org.testng.annotations.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Chạy testng.xml theo thứ tự dữ liệu. Mỗi @Test tương ứng một mã ca trong báo cáo. */
@Listeners(CaseResults.class)
public class SmartLockerTest extends Browser {
    private Browser admin, second, winner;
    private String pinB01, savedB09, pinQR, winnerUrl;
    private String pin13, order13, expiredQr, overdueUrl, pin16, order16;

    public SmartLockerTest() {
        super(new TestEnvironment());
    }

    @BeforeClass
    public void setUp() throws Exception {
        env.start();
        startBrowser();
        admin = anotherBrowser();
        admin.login("admin");
        second = anotherBrowser();
    }

    @AfterMethod(alwaysRun = true)
    public void captureFailure(ITestResult result) {
        if (result.getStatus() != ITestResult.FAILURE || d == null) return;
        try {
            String id = result.getMethod().getMethodName().substring(0, 4);
            Files.write(env.evidence.resolve(id + "-FAIL.png"), d.getScreenshotAs(OutputType.BYTES));
        } catch (Exception e) {
            System.err.println("Không chụp được ảnh lỗi: " + e.getClass().getSimpleName());
        }
    }

    @AfterClass(alwaysRun = true)
    public void tearDown(ITestContext context) throws Exception {
        try (var environment = env; var client = this; var manager = admin; var other = second) {
            if (context.getPassedTests().size() == 52) {
                env.sql("verify.sql");
                System.out.println("SQL cuối đợt: PASS");
            }
        }
    }

    @Test(priority = 1,
          description = "Tạo tài khoản khách hàng.")
    public void TC01_DangKyTaiKhoan() throws Exception {
        go("/login");
        click("a[href$='/register']");
        has("h1","Tạo tài khoản");
        input("name","Khách hàng 1003");
        input("email","1003@smartlocker.local");
        input("password",env.password);
        input("confirm",env.password);
        click("form[action$='/register'] button[type=submit]");
        Assert.assertTrue(url().endsWith("/login"));
        login("1003");
        Assert.assertTrue(count("[data-search]")==1);
        env.sql("seed.sql");
    }

    @Test(priority = 2, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Thêm ngăn và kiểm tra ID tự tăng.")
    public void TC17_ThemNgan() throws Exception {
        login("admin");
        go("/");
        Assert.assertTrue(url().endsWith("/admin"));
        go("/admin/lockers?q=B-12");
        Assert.assertTrue(count("input[name=ids]") == 0);
        {
            click("a[href*='/admin/lockers/new']");
            Assert.assertTrue(count("[data-clear-field]") == 6);
            input("code", "B-12");
            pick(field + "area]", "2");
            pick(field + "type]", "1");
            pick(field + "cabinet]", "3");
            input("position", "6");
            pick(field + "status]", "AVAILABLE");
            click(save);
            Assert.assertTrue(value(".search-filters input[name=q]").equals("B-12"));
            has("tbody th a", "132");
        }
    }

    @Test(priority = 3, dependsOnMethods = "TC17_ThemNgan",
          description = "Đối chiếu số ngăn và doanh thu.")
    public void TC14_TongQuanDoanhThu() throws Exception {
        login("admin");
        go("/admin?from=2026-11-26&through=2026-12-14");
        List<WebElement> cells = list(".metric strong");
        Assert.assertTrue(cells.get(0).getText().contains("6 / 28") && cells.get(1).getText().equals("20")
                && cells.get(2).getText().equals("2"));
        has("tfoot", "102.000");
        Assert.assertTrue(count("tbody tr") == 3);
        shot("main", "dashboard");
    }

    @Test(priority = 4, dependsOnMethods = "TC17_ThemNgan",
          description = "Đối chiếu trạng thái đơn.")
    public void TC15_DanhSachDon() throws Exception {
        login("admin");
        go("/admin/rentals");
        pick("select[name=status]","");
        click("form[action$='/admin/rentals'] button");
        Assert.assertTrue(list("tbody th").stream().map(WebElement::getText).collect(java.util.stream.Collectors.toSet())
                .equals(Set.of("#1","#2","#1002","#2002","#2003","#2004","#2005","#3003")));
        for (var row : list("tbody tr")) {
            String id = row.findElement(By.tagName("th")).getText();
            Assert.assertTrue(row.findElement(By.cssSelector(".status")).getDomProperty("textContent").strip().equals(
                    Set.of("#2","#3003").contains(id) ? "Hoàn tất" : "Quá hạn"));
        }
        Assert.assertTrue(count("tbody tr") == 8
                && list("tbody tr").stream().filter(e -> e.getDomProperty("textContent").contains("Quá hạn"))
                        .count() == 6
                && list("tbody tr").stream().filter(e -> e.getDomProperty("textContent").contains("Hoàn tất"))
                        .count() == 2);
        has("tbody", "3003", "2004");
        click("a[href$='/admin/rentals/2004']");
        has("h1","2004","A-02");
        has(".facts","15.000");
        has(".facts div:nth-child(2) dd","M");
        probe("initial","8:6:2:1:1");
        probe("historical","3:35000:8:102000");
    }

    @Test(priority = 5, dependsOnMethods = "TC17_ThemNgan",
          description = "Kiểm tra phân trang.")
    public void TC16_PhanTrang() throws Exception {
        login("admin");
        go("/admin/lockers");
        Assert.assertTrue(count("tbody tr") == 15);
        click("[title='Trang cuối']");
        Assert.assertTrue(count("tbody tr") == 13
                && list("tbody th a").getLast().getDomProperty("textContent").strip().equals("132"));
        click("[title='Trang đầu']");
        Assert.assertTrue(count("tbody tr") == 15);
    }

    @Test(priority = 6, dependsOnMethods = "TC17_ThemNgan",
          description = "Xóa nội dung và cập nhật ngăn.")
    public void TC18_XoaFormVaCapNhat() throws Exception {
        login("admin");
        go("/admin/lockers?q=B-12");
        click("tbody th a");
        Assert.assertTrue(value(field + "position]").equals("6") && value(field + "code]").equals("B-12"));
        shot("form[data-clear-form]", "form");
        click("[data-clear-inputs]");
        Assert.assertTrue(count("[data-clear-field]") == 6
                && list("[data-clear-field]").stream().allMatch(e -> e.getDomProperty("value").isEmpty()));
        has("h1", "132");
        d.navigate().refresh();
        pick(field + "status]", "MAINTENANCE");
        click(save);
        Assert.assertTrue(value(".search-filters input[name=q]").equals("B-12"));
        has("tbody", "Bảo trì");
        click("tbody th a");
        pick(field + "status]", "AVAILABLE");
        click(save);
        has("tbody", "Còn trống");
    }

    @Test(priority = 7, dependsOnMethods = "TC17_ThemNgan",
          description = "Hủy thao tác xóa.")
    public void TC19_HuyXoa() throws Exception {
        login("admin");
        go("/admin/lockers?q=B-12");
        click("[data-check-all]");
        click("#delete-selected");
        has("dialog[open]", "B-12");
        has("[data-delete-count]", "1");
        shot("dialog[open]", "delete");
        click("[data-cancel-delete]");
        has("tbody th a", "132");
    }

    @Test(priority = 8, dependsOnMethods = "TC17_ThemNgan",
          description = "Chặn xóa nhóm có ngăn đang thuê.")
    public void TC34_BaoVeNganDangThue() throws Exception {
        login("admin");
        go("/admin/lockers?q=B-");
        Assert.assertTrue(!el("input[value='128'][name=ids]").isEnabled());
        probe("archive","Tủ còn đơn có hiệu lực. Chỉ có thể thay đổi tủ sau khi xử lý các đơn này. 2:OVERDUE");
        go("/admin/lockers?q=B-");
        has("tbody","B-07","B-10");
        Assert.assertTrue(!el("input[value='128'][name=ids]").isEnabled() && el("input[value='131'][name=ids]").isEnabled());
        shot("tbody","protected");
    }

    @Test(priority = 9, dependsOnMethods = "TC17_ThemNgan",
          description = "Từ chối mã trùng và cỡ sai.")
    public void TC42_ChanMaTrungVaSaiCo() throws Exception {
        login("admin");
        go("/admin/lockers/new");
        input("code", "B-12");
        pick(field + "area]", "2");
        pick(field + "type]", "1");
        pick(field + "status]", "AVAILABLE");
        click(save);
        has(nt, "đã tồn tại");
        go("/admin/lockers/132/edit");
        pick(field + "type]", "3");
        click(save);
        has(nt, "cỡ S");
    }

    @Test(priority = 10,
          description = "Kiểm tra nút hiện mật khẩu và thông báo.")
    public void TC40_HienMatKhauVaThongBao() throws Exception {
        anonymous();
        input("password", env.password);
        for (String t : new String[] { "text", "password" }) {
            click("[data-toggle-password]");
            Assert.assertTrue(t.equals(el("#login-password").getDomProperty("type")) && env.password.equals(value("#login-password")));
        }
        go("/login?logout");
        click(".notification-close");
        Assert.assertTrue(count(".notification") == 0);
        go("/login?logout");
        long t = System.currentTimeMillis();
        Assert.assertTrue(count(".notification-progress") > 0);
        new WebDriverWait(d, Duration.ofSeconds(9)).until(dr -> count(".notification") == 0);
        long dt = System.currentTimeMillis() - t;
        Assert.assertTrue(dt > 3700 && dt < 7300);
    }

    @Test(priority = 11, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Phân biệt lỗi định dạng email và lỗi mật khẩu.")
    public void TC02_SaiEmailVaMatKhau() throws Exception {
        anonymous();
        input("email", "admin");
        input("password", "x");
        click("form[data-login] button[type=submit]");
        Assert.assertTrue("true".equals(el("input[name=email]").getDomAttribute("aria-invalid")));
        has("#login-email-error", "không hợp lệ");
        input("email", "1003@smartlocker.local");
        click("form[data-login] button[type=submit]");
        has(nt, "Email hoặc mật khẩu chưa đúng");
        Assert.assertTrue(value("input[name=email]").equals("1003@smartlocker.local")
                && value("input[name=password]").isEmpty());
    }

    @Test(priority = 12, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Từ chối email trùng và kết thúc phiên đăng nhập.")
    public void TC26_EmailTrungVaDangXuat() throws Exception {
        anonymous();
        go("/register");
        input("name", "Quản trị viên");
        input("email", "admin@smartlocker.local");
        input("password", env.password);
        input("confirm", env.password);
        click("form[action$='/register'] button[type=submit]");
        has(nt, "đã được đăng ký");
        login("1003");
        click(".btn-logout");
        go("/rentals");
        Assert.assertTrue(url().endsWith("/login"));
    }

    @Test(priority = 13, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Đăng nhập bằng tài khoản hợp lệ.")
    public void TC03_DangNhap() throws Exception {
        anonymous();
        input("email", "1003@smartlocker.local");
        input("password", env.password);
        Assert.assertEquals(value("input[name=email]"), "1003@smartlocker.local");
        Assert.assertEquals(el("input[name=password]").getDomProperty("type"), "password");
        click("form[data-login] button[type=submit]");
        Assert.assertTrue(count("[data-search]") == 1);
        Assert.assertTrue(count("select[name=area]") > 0);
    }

    @Test(priority = 14, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Kiểm tra trang mặc định và quyền quản trị.")
    public void TC27_PhanQuyen() throws Exception {
        anonymous();
        login("1003");
        go("/");
        Assert.assertTrue(count("[data-search]") == 1);
        go("/admin");
        Object rc = d.executeScript("return performance.getEntriesByType('navigation')[0].responseStatus");
        Assert.assertTrue(String.valueOf(rc).equals("403") || txt("body").contains("403"));
        login("admin");
        go("/");
        Assert.assertTrue(url().endsWith("/admin"));
    }

    @Test(priority = 15, dependsOnMethods = "TC17_ThemNgan",
          description = "Đối chiếu sơ đồ, địa chỉ và liên kết bản đồ.")
    public void TC28_SoDoVaDiaChi() throws Exception {
        login("1003");
        go("/find?area=1&mode=now");
        has(".cabinet-nav", "1/2");
        Assert.assertTrue(count(".locker-tile") == 6 && count(".locker-slot") == 4 && count(".tile-action") == 0);
        shot(".map-panel", "a1");
        click("[title='Tủ sau']");
        has(".cabinet-nav", "2/2");
        Assert.assertTrue(count(".tile-action") == 11);
        has(".cabinet-info", "Mũi Tấn");
        Assert.assertTrue(URLDecoder.decode(el(".cabinet-info a").getDomProperty("href"), UTF_8).contains("Mũi Tấn"));
    }

    @Test(priority = 16, dependsOnMethods = "TC17_ThemNgan",
          description = "Chuyển giữa các cụm tủ trong một khu vực.")
    public void TC04_ChuyenCumTu() throws Exception {
        login("1003");
        pick("select[name=area]", "1");
        click("form[data-search] button[type=submit]");
        has(".cabinet-nav", "1/2");
        click("[title='Tủ sau']");
        has(".cabinet-nav", "2/2");
        click("[title='Tủ đầu tiên']");
        has(".cabinet-nav", "1/2");
    }

    @Test(priority = 17, dependsOnMethods = "TC17_ThemNgan",
          description = "Lọc ngăn M còn trống và kiểm tra giá.")
    public void TC05_LocNganTrongCoM() throws Exception {
        login("1003");
        pick("select[name=area]", "1");
        pick("select[name=size]", "M");
        click("input[name=availableOnly]");
        click("form[data-search] button[type=submit]");
        if (txt(".cabinet-nav").contains("1/2")) click("[title='Tủ sau']");
        Assert.assertTrue(el("input[name=availableOnly]").isSelected());
        Assert.assertEquals(count(".tile-action"), 3);
        Assert.assertTrue(list(".locker-tile h3").stream().map(WebElement::getText).toList()
                .equals(List.of("A-19", "A-20", "A-21")));
        has(".locker-tile", "15.000");
        shot(".map-panel", "a2");
    }

    @Test(priority = 18, dependsOnMethods = "TC17_ThemNgan",
          description = "Kiểm tra báo giá trước khi thanh toán.")
    public void TC06_BaoGiaThue() throws Exception {
        login("1003");
        go("/find?area=1&mode=now&size=M&availableOnly=true&cabinet=2");
        click(".tile-action");
        has(".receipt-title", "A-19");
        has(".facts", "15.000", "M");
        input("minutes", "60");
        click(show);
        has(".facts", "1 giờ", "Mũi Tấn");
        has(".receipt-total", "15.000");
        has("main", "Mũi Tấn", "20.000");
    }

    @Test(priority = 19, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Lọc đơn theo trạng thái.")
    public void TC44_LocLichSu() throws Exception {
        login("1003");
        go("/rentals?filter=current");
        has("main", "A-02");
        Assert.assertTrue(!txt("main").contains("Hoàn tất"));
        go("/rentals?filter=history");
        has("main", "A-05", "B-01");
        Assert.assertTrue(!txt("main").contains("Quá hạn"));
    }

    @Test(priority = 20, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Chặn truy cập đơn của khách khác.")
    public void TC45_ChanXemDonNguoiKhac() throws Exception {
        login("1003");
        go("/rentals?filter=all");
        Assert.assertEquals(count("a[href$='/rentals/1']"), 0);
        go("/rentals/1");
        Assert.assertTrue(!txt("main").contains("B-07"));
        has("main", "Không tìm thấy đơn thuê");
    }

    @Test(priority = 21,
          description = "Chuẩn hóa email.")
    public void TC21_KiemTraEmail() throws Exception {
        login("admin");
        testValue(21, "  ADMIN@SMARTLOCKER.LOCAL  ", "admin@smartlocker.local");
        testValue(21, "admin", "rejected");
    }

    @Test(priority = 22,
          description = "Kiểm tra độ dài mật khẩu.")
    public void TC22_DoDaiMatKhau() throws Exception {
        login("admin");
        for (int n : new int[] { 7, 8 })
            testValue(22, "a".repeat(n), n == 7 ? "rejected" : "accepted");
        testValue(22, "é".repeat(36), "accepted");
        testValue(22, "é".repeat(36) + "a", "rejected");
    }

    @Test(priority = 23,
          description = "Kiểm tra thời lượng thuê.")
    public void TC23_GioiHanThoiLuong() throws Exception {
        login("admin");
        for (int m : new int[] { 9, 10, 720, 721 })
            testValue(23, "" + m, (m == 9 || m == 721) ? "rejected" : "" + m);
    }

    @Test(priority = 24,
          description = "Đổi giờ sang UTC.")
    public void TC24_MuiGioVaLichQuaKhu() throws Exception {
        login("admin");
        testValue(24, "2026-12-16T16:49", "2026-12-16T09:49 2026-12-16T09:59");
        testValue(24, "2026-12-05T16:49", "rejected");
    }

    @Test(priority = 25,
          description = "Tính phí quá hạn.")
    public void TC25_MocTinhPhi() throws Exception {
        login("admin");
        for (int[] a : new int[][] { { 15, 0 }, { 16, 20000 }, { 60, 20000 }, { 61, 40000 } })
            testValue(25, "" + a[0], "" + a[1]);
    }

    @Test(priority = 26, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Tạo đơn và nhận mã mở ngăn.")
    public void TC07_ThueVaNhanMa() throws Exception {
        login("1003");
        go("/reserve?locker=122&mode=now");
        pinB01 = code(60, 10000);
        detail();
        has("h1", "B-01");
        has(".facts", "10.000", "10:00", "11:00");
    }

    @Test(priority = 27, dependsOnMethods = "TC07_ThueVaNhanMa",
          description = "Mở tủ bằng PIN sai và đúng.")
    public void TC08_MoBangPIN() throws Exception {
        input("secret", pinB01.equals("000000") ? "111111" : "000000");
        click(op);
        has(nt, "không đúng");
        input("secret", pinB01);
        click(op);
        has(status, "Đang thuê");
    }

    @Test(priority = 28, dependsOnMethods = "TC08_MoBangPIN",
          description = "Gia hạn và tính tiền thuê.")
    public void TC09_GiaHan() throws Exception {
        pick("select[name=hours]", "1");
        click(ext);
        has(".facts", "20.000", "12:00");
        has("aside .activity", "Gia hạn");
    }

    @Test(priority = 29, dependsOnMethods = "TC09_GiaHan",
          description = "Trả tủ đúng hạn.")
    public void TC10_TraDungHan() throws Exception {
        input("pin", pinB01);
        click("form[action$='/checkout'] button");
        has(status, "Hoàn tất");
        Assert.assertTrue(!txt("aside .activity").contains("Phí quá hạn"));
    }

    @Test(priority = 30, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Đặt trước theo giờ và phút.")
    public void TC11_DatTruocTheoPhut() throws Exception {
        login("1003");
        String path = "/reserve?locker=130&mode=scheduled&start=" + day + "T16:49";
        go(path);
        Assert.assertTrue(count(".booking-availability") == 1);
        has(".facts", "16:49");
    }

    @Test(priority = 31, dependsOnMethods = "TC11_DatTruocTheoPhut",
          description = "Loại khoảng đã đặt khỏi lịch trống.")
    public void TC12_LoaiLichDaDat() throws Exception {
        String path = "/reserve?locker=130&mode=scheduled&start=" + day + "T16:49";
        code(10, 1667);
        detail();
        savedB09 = url();
        go(path.replace("16:49", "16:48"));
        has(".booking-windows", "16:49", "16:59");
    }

    @Test(priority = 32, dependsOnMethods = "TC12_LoaiLichDaDat",
          description = "Hủy đơn và hoàn tiền.")
    public void TC13_HuyVaHoanTien() throws Exception {
        d.get(savedB09);
        click("form[action$='/cancel'] button");
        confirm();
        has(status, "Đã hủy");
        has("main", "Hoàn tiền", "1.667");
    }

    @Test(priority = 33, dependsOnMethods = "TC13_HuyVaHoanTien",
          description = "Giữ ngăn khi chờ thanh toán.")
    public void TC37_GiuChoVaHetHan() throws Exception {
        login("1003");
        Browser a = admin;
        a.probe("bank","16:00");
        try {
            second.login("2");
            String path = "/reserve?locker=130&mode=scheduled&minutes=10&start="+day+"T16:49";
            String closed = startBank(path,"1.667");
            a.probe("bankState","PENDING:0:1:0:0:0:0");
            shot(".panel.card-pad","qr-hold");
            second.go(path);
            Assert.assertTrue(second.count(submit)==0);
            second.has("body","không còn trống");
            a.probe("expire","16:11");
            checkPending();
            d.get(closed);
            has("body","thanh toán đã đóng");
            a.probe("bankState","CLOSED:0:0:0:0:0:0");
            second.go(path);
            second.has(submit,"VietQR");
        } finally {
            a.probe("reset","reset");
        }
    }

    @Test(priority = 34, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Đối chiếu tiền đã nhận và tránh ghi nhận trùng.")
    public void TC38_DoiChieuVaThanhToanHaiThe() throws Exception {
        login("1003");
        Browser a = admin;
        a.probe("bank","16:00");
        try {
            // Chỉ xét các khoản thuê của 8 đơn gốc, kể cả khi TC07 và TC12 đã tạo đơn mới.
            a.probe("historical","3:35000:8:102000");
            String booked = startBank("/reserve?locker=119&mode=scheduled&minutes=60&start="+day+"T17:30","15.000");
            String firstTab = d.getWindowHandle();
            d.switchTo().newWindow(WindowType.TAB);
            d.get(booked);
            el("[data-payment-status]");
            a.probe("paid","PAID");
            checkPending();
            new WebDriverWait(d,Duration.ofSeconds(8)).until(driver -> url().contains("/rentals/"));
            String first = url().replace("/credential","");
            Assert.assertTrue(first.matches(".*/rentals/[0-9]+"));
            a.probe("bankState","BOOKED:15000:0:1:1:1:15000");
            d.close();
            d.switchTo().window(firstTab);
            checkPending();
            new WebDriverWait(d,Duration.ofSeconds(8)).until(driver -> url().contains("/rentals/"));
            Assert.assertTrue(url().replace("/credential","").equals(first));
            d.get(booked);
            Assert.assertTrue(url().equals(first));
            has("main","A-19","15.000");
            a.probe("bankState","BOOKED:15000:0:1:1:1:15000");
        } finally {
            a.probe("reset","reset");
        }
    }

    @Test(priority = 35, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Xử lý khoản thanh toán đến sau giờ thuê.")
    public void TC39_ThanhToanSauGioThue() throws Exception {
        login("1003");
        Browser a = admin;
        a.probe("bank","16:00");
        try {
            a.probe("evening","20:20");
            String review = startBank("/reserve?locker=115&mode=scheduled&minutes=60&start="+day+"T20:27","10.000");
            a.probe("bankState","PENDING:0:1:0:0:0:0");
            a.probe("latePaid","21:28");
            checkPending();
            d.get(review);
            has("body","cần đối soát");
            Assert.assertTrue(count("[data-pin]")==0);
            a.probe("bankState","REVIEW:10000:0:0:0:0:0");
            a.go("/admin");
            a.has(".activity",review.substring(review.lastIndexOf('/')+1),"10.000","#115");
            a.shot(".activity","review");
        } finally {
            a.probe("reset","reset");
        }
    }

    @Test(priority = 36, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Chặn đặt trùng ngăn và giờ.")
    public void TC29_DatDongThoi() throws Exception {
        Browser other = second;
        login("1003");
        other.login("2");
        List<Browser> pair = List.of(this, other);
        for (Browser h : pair) {
            h.go("/reserve?locker=115&mode=scheduled&minutes=60&start=" + day + "T20:27");
            Assert.assertTrue(h.value("input[name=amount]").equals("10000"));
        }
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = pair.stream().map(h -> pool.submit(() -> {
                var button = h.el(submit);
                gate.await(8, TimeUnit.SECONDS);
                button.click();
                h.pause();
                return new WebDriverWait(h.d, Duration.ofSeconds(15)).until(driver -> {
                    String result = h.url();
                    return result.contains("/find") || result.endsWith("/credential") ? result : null;
                });
            })).toList();
            String u = tasks.get(0).get(), v = tasks.get(1).get();
            boolean first = u.endsWith("/credential");
            if (!(first ? v : u).contains("/find") || !(first ? u : v).endsWith("/credential"))
                throw new AssertionError("Unexpected redirects: " + URI.create(u).getPath() + ", " + URI.create(v).getPath());
            admin.probe("race","1:1:10000");
            winner = first ? this : other;
            winnerUrl = (first ? u : v).replace("/credential", "");
        }
    }

    @Test(priority = 37, dependsOnMethods = "TC29_DatDongThoi",
          description = "Ngăn ghi nhận trùng khi gửi lại yêu cầu.")
    public void TC30_GuiLaiYeuCau() throws Exception {
        winner.d.navigate().back();
        winner.click(submit);
        new WebDriverWait(winner.d,Duration.ofSeconds(10)).until(ExpectedConditions.urlToBe(winnerUrl));
        admin.probe("race","1:1:10000");
    }

    @Test(priority = 38, dependsOnMethods = "TC10_TraDungHan",
          description = "Mở ngăn bằng QR.")
    public void TC41_MoBangQR() throws Exception {
        login("1003");
        go("/reserve?locker=122&mode=now&minutes=60");
        click(submit);
        pinQR = txt("[data-pin]");
        click(".qr-block a");
        new WebDriverWait(d, Duration.ofSeconds(6))
                .until(ExpectedConditions.elementToBeClickable(By.cssSelector("[data-qr-form] button")));
        click("[data-qr-form] button");
        has("main", "bằng QR");
    }

    @Test(priority = 39, dependsOnMethods = "TC41_MoBangQR",
          description = "Kiểm tra mã mở tủ sau khi cấp lại.")
    public void TC35_CapLaiPIN() throws Exception {
        String id = url().substring(url().lastIndexOf('/') + 1);
        Browser a = admin;
        a.go("/admin/rentals/" + id);
        a.click("form[action$='/reset'] button");
        a.confirm();
        String next = a.txt("[data-pin]");
        Assert.assertTrue(!next.equals(pinQR) && next.matches("[0-9]{6}"));
        input("secret", pinQR);
        click(op);
        has(nt, "không đúng");
        input("secret", next);
        click(op);
        has("main", "bằng PIN");
    }

    @Test(priority = 40, dependsOnMethods = "TC35_CapLaiPIN",
          description = "Chặn gia hạn trùng lịch.")
    public void TC32_TuChoiGiaHanTrungLich() throws Exception {
        second.login("2");
        String future = "2026-12-14T11:30";
        second.go("/reserve?locker=122&mode=scheduled&minutes=60&start=" + future);
        second.click(submit);
        second.el("[data-pin]");
        pick("select[name=hours]", "1");
        click(ext);
        has(".facts", "10.000");
        has(nt, "Đã có đơn đặt");
    }

    @Test(priority = 41, dependsOnMethods = "TC17_ThemNgan",
          description = "Xóa nhiều ngăn.")
    public void TC33_XoaNhieuNgan() throws Exception {
        login("admin");
        go("/admin/lockers?q=B-");
        for (int i : new int[] { 131, 132 })
            click("input[name=ids][value='" + i + "']");
        click("#delete-selected");
        has("[data-delete-count]", "2");
        has("dialog[open]", "B-10", "B-12");
        shot("dialog[open]", "multi");
        click("[data-cancel-delete]");
        Assert.assertTrue(count("input[name=ids]") == 11);
        for (int i : new int[] { 131, 132 }) {
            WebElement e = el("input[name=ids][value='" + i + "']");
            if (!e.isSelected())
                e.click();
        }
        click("#delete-selected");
        click("[data-confirm-delete]");
        Assert.assertTrue(count("input[name=ids]") == 9);
        Assert.assertTrue(!txt("tbody").contains("B-10") && !txt("tbody").contains("B-12"));
    }

    @Test(priority = 42, dependsOnMethods = "TC13_HuyVaHoanTien",
          description = "Giữ lịch sử khi ẩn ngăn.")
    public void TC20_AnNganCoLichSu() throws Exception {
        login("admin");
        go("/admin/lockers?q=B-09");
        click("[data-check-all]");
        click("#delete-selected");
        has("[data-delete-count]", "1");
        click("[data-confirm-delete]");
        Assert.assertTrue(count("input[name=ids]") == 0);
        probe("hidden","1:CANCELLED:2:1:0");
    }

    @Test(priority = 43, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Thu hồi ngăn quá hạn trên 24 giờ.")
    public void TC36_ThuHoiSau24Gio() throws Exception {
        login("admin");
        testValue(36, "1440", "false");
        testValue(36, "1441", "true");
        go("/admin/rentals/2004");
        set("[name=reason]", "Đơn 2004 quá hạn trên 24 giờ");
        click("form[action$='/force'] button");
        confirm();
        has("main", "Đã thu hồi");
        probe("force","FORCED:1");
    }

    @Test(priority = 44, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Hiển thị và thu phí quá hạn.")
    public void TC31_HienThiVaThuPhiTre() throws Exception {
        try (Browser a = anotherBrowser()) {
            a.login("admin");
            a.probe("late","00:34:38.791");
            try {
                a.go("/admin/rentals/1");
                a.click("form[action$='/reset'] button");
                a.confirm();
                String pin = a.txt("[data-pin]");
                login("2");
                go("/rentals/1");
                has(status,"Quá hạn");
                String end = "form[action$='/checkout'] button";
                boolean upfront = txt(end).contains("15.000");
                shot("form[action$='/checkout']","initial-fee");
                if (!upfront) throw new AssertionError("TC31: overdue fee not visible on first display");
                has(end,"15.000");
                Assert.assertTrue(new BigDecimal(value("input[name=fee]")).intValueExact()==15000);
                shot("form[action$='/checkout']","fee");
                input("pin",pin);
                click(end);
                has(status,"Hoàn tất");
                has("aside .activity","Phí quá hạn","15.000");
                shot("aside .panel","overdue");
                a.probe("fee","COMPLETED:960:1:15000:AVAILABLE");

            } finally {
                a.probe("reset","reset");
            }
        }
    }

    @Test(priority = 45, dependsOnMethods = "TC30_GuiLaiYeuCau",
          description = "Kết thúc đơn chưa mở ngăn.")
    public void TC43_DonChuaMoNgan() throws Exception {
        login("admin");
        probe("before","21:26");
        try {
            String path = "/admin/rentals/" + winnerUrl.substring(winnerUrl.lastIndexOf('/')+1);
            go(path);
            has("main","A-15","Đã đặt");
            probe("noshow","CONFIRMED:0:0:0");
            probe("job","21:28");
            go(path);
            has("main","A-15","Hoàn tất","khách chưa mở tủ");
            shot(".timeline","noshow");
            probe("noshow","COMPLETED:0:1:0");
        } finally {
            probe("reset","reset");
        }
    }

    @Test(priority = 46, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Mã gia hạn hết hiệu lực.")
    public void TC46_HetHanMaGiaHan() throws Exception {
        login("1003");
        Browser a = admin;
        a.probe("bank","16:00");
        pin13 = paidNow(a,113);
        order13 = url();
        has(".facts","17:00","10.000");
        has(ext,"VietQR");
        pick("select[name=hours]","1");
        click(ext);
        has("main","Gia hạn","10.000","thêm 1 giờ");
        expiredQr = url();
        el(".payment-qr img");
        a.probe("charge","EXTENSION:PENDING:10000:0:0");
        a.probe("A13","OPENED:60:10000:0:0:0:OCCUPIED:1");
        d.get(order13);
        Assert.assertTrue(count(ext)==0 && count(checkout)==0);
        click("a[href*='/payments/']");
        Assert.assertTrue(expiredQr.equals(url()));
        a.probe("expire","16:11");
        checkPending();
        d.get(expiredQr);
        has("body","thanh toán đã đóng");
        a.probe("charge","EXTENSION:CLOSED:10000:0:0");
        a.probe("A13","OPENED:60:10000:0:0:0:OCCUPIED:1");
    }

    @Test(priority = 47, dependsOnMethods = "TC46_HetHanMaGiaHan",
          description = "Gia hạn khi nhận đủ tiền.")
    public void TC47_ThanhToanGiaHan() throws Exception {
        Browser a = admin;
        d.get(order13);
        pick("select[name=hours]","1");
        click(ext);
        String renewal=url();
        Assert.assertTrue(!renewal.equals(expiredQr));
        has("main","10.000","Gia hạn");
        shot(".panel.card-pad","extension-qr");
        a.probe("paid","PAID");
        checkPending();
        new WebDriverWait(d,Duration.ofSeconds(9)).until(ExpectedConditions.urlToBe(order13));
        d.get(renewal);
        Assert.assertTrue(url().equals(order13));
        has(".facts","18:00","20.000");
        has("aside","Gia hạn","10.000");
        a.probe("charge","EXTENSION:BOOKED:10000:10000:1");
        a.probe("A13","OPENED:120:20000:1:10000:0:OCCUPIED:1");
        a.probe("renewal","1:1:1");
        shot("aside .panel","extension-ledger");
    }

    @Test(priority = 48, dependsOnMethods = "TC47_ThanhToanGiaHan",
          description = "Kiểm tra PIN trước khi thu phí.")
    public void TC48_TaoMaQuaHanSauPIN() throws Exception {
        Browser a = admin;
        a.probe("extraLate","18:16");
        d.get(order13);
        has(checkout,"15.000","VietQR");
        input("pin",pin13.equals("000000") ? "111111" : "000000");
        click(checkout);
        has(nt,"không đúng");
        a.probe("noQr","0");
        input("pin",pin13);
        click(checkout);
        overdueUrl=url();
        has("main","Phí quá hạn","15.000");
        el(".payment-qr img");
        a.probe("charge","OVERDUE:PENDING:15000:0:0");
        a.probe("A13","IN_USE:120:20000:1:10000:0:OCCUPIED:1");
        shot(".panel.card-pad","overdue-qr");
        go("/rentals");
        has("main","Phí quá hạn","15.000","Chờ xác nhận");
        d.get(overdueUrl);
    }

    @Test(priority = 49, dependsOnMethods = "TC48_TaoMaQuaHanSauPIN",
          description = "Trả tủ sau khi nộp phí quá hạn.")
    public void TC49_ThuPhiVaTraNgan() throws Exception {
        Browser a = admin;
        a.probe("paid","PAID");
        checkPending();
        new WebDriverWait(d,Duration.ofSeconds(9)).until(ExpectedConditions.urlToBe(order13));
        d.get(overdueUrl);
        Assert.assertTrue(url().equals(order13));
        has(status,"Hoàn tất");
        has("aside .activity","Phí quá hạn","15.000","Gia hạn");
        Assert.assertTrue(count(checkout)==0);
        shot("aside .panel","extra-ledger");
        a.probe("charge","OVERDUE:BOOKED:15000:15000:1");
        a.probe("A13","COMPLETED:120:20000:1:10000:15000:AVAILABLE:0");
        a.probe("closed","1:1:35000");
    }

    @Test(priority = 50, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Trả tủ khi tiền gia hạn chưa đủ.")
    public void TC50_TraKhiChoDoiSoat() throws Exception {
        login("1003");
        Browser a = admin;
        a.probe("bank","16:00");
        a.probe("extraLate","18:16");
        String pin14 = paidNow(a,114);
        String reviewOrder=url();
        click(ext);
        String mismatch=url();
        has("main","10.000","Gia hạn");
        a.probe("shortPaid","9000");
        checkPending();
        d.get(mismatch);
        has("body","cần đối soát");
        a.probe("charge","EXTENSION:REVIEW:10000:9000:0");
        a.probe("A14","OPENED:60:10000:0:0:0:OCCUPIED:1");
        d.get(reviewOrder);
        has("main","cần đối soát");
        Assert.assertTrue(count(ext)==0);
        a.go("/admin");
        a.has(".activity","#114","9.000","Gia hạn");
        has("main","trả tủ theo hạn cũ");
        input("pin",pin14);
        click(checkout);
        has(status,"Hoàn tất");
        a.probe("A14","COMPLETED:60:10000:0:0:0:AVAILABLE:0");
        a.probe("charge","EXTENSION:REVIEW:10000:9000:0");
    }

    @Test(priority = 51, dependsOnMethods = "TC01_DangKyTaiKhoan",
          description = "Từ chối gia hạn trùng giờ đã đặt.")
    public void TC51_TrungLichKhiGiaHan() throws Exception {
        login("1003");
        Browser a = admin;
        a.probe("bank","16:00");
        a.probe("extraLate","18:16");
        pin16=paidNow(a,116);
        order16=url();
        try (var other=anotherBrowser()) {
            other.login("2");
            other.startBank("/reserve?locker=116&mode=scheduled&minutes=60&start="+day+"T19:46","10.000");
            a.probe("paid","PAID");
            other.checkPending();
            other.el("[data-pin]");
            pick("select[name=hours]","1");
            click(ext);
            has(nt,"Đã có đơn đặt");
            a.probe("A16charges","0");

        }
    }

    @Test(priority = 52, dependsOnMethods = "TC51_TrungLichKhiGiaHan",
          description = "Trả tủ đúng hạn sau khi thuê qua ngân hàng.")
    public void TC52_TraDungHanSauVietQR() throws Exception {
        Browser a = admin;
        d.get(order16);
        has(checkout,"Trả tủ");
        input("pin",pin16);
        click(checkout);
        has(status,"Hoàn tất");
        a.probe("A16charges","0");
        a.probe("onTime","1:10000:COMPLETED");
    }

}
