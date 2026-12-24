package vn.smartlocker.tests;

import org.openqa.selenium.*;
import org.openqa.selenium.chrome.*;
import org.openqa.selenium.support.ui.*;
import org.testng.Assert;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Các thao tác dùng chung cho một phiên Chrome. Mỗi vai trò có cookie riêng. */
class Browser implements AutoCloseable {
    final TestEnvironment env;
    ChromeDriver d;
    static final String day = TestEnvironment.DAY;
    static final String checkout = "form[action$='/checkout'] button";
    static final String field = "[data-clear-field][name=", save = "form[data-clear-form] button[type=submit]",
            submit = "form[method=post][action$='/reserve'] button",
            show = "form.reserve-duration button[type=submit]", nt = "[data-notifications]",
            status = ".page-head .status", op = "form[action$='/open'] button",
            ext = "form[action$='/extend'] button";

    Browser(TestEnvironment environment) {
        env = environment;
    }

    Browser anotherBrowser() {
        Browser browser = new Browser(env);
        browser.startBrowser();
        return browser;
    }

    void startBrowser() {
        ChromeOptions cfg = new ChromeOptions();
        if (!Boolean.getBoolean("showBrowser")) cfg.addArguments("--headless=new");
        cfg.addArguments("--disable-background-networking", "--disable-sync",
                "--no-first-run", "--window-size=1440,1600", "--lang=vi-VN", "--disable-notifications",
                "--disable-extensions", "--no-proxy-server");
        cfg.setExperimentalOption("prefs",
                Map.of("credentials_enable_service", false, "profile.password_manager_enabled", false));
        d = new ChromeDriver(cfg);
        d.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(25));
    }

    @Override public void close() {
        if (d != null) {
            try { d.quit(); } finally { d = null; }
        }
    }

    void anonymous() {
        d.manage().deleteAllCookies();
        go("/");
        Assert.assertTrue(url().endsWith("/login"), "Trang chủ phải yêu cầu đăng nhập");
    }

    String url() {
        return d.getCurrentUrl();
    }

    void go(String path) {
        d.get(env.base + path);
    }

    WebElement el(String css) {
        return new WebDriverWait(d, Duration.ofSeconds(5))
                .until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(css)));
    }

    List<WebElement> list(String css) {
        return d.findElements(By.cssSelector(css));
    }

    int count(String css) {
        return list(css).size();
    }

    String txt(String css) {
        return el(css).getDomProperty("textContent").strip();
    }

    String value(String css) {
        return el(css).getDomProperty("value");
    }

    void set(String css, String s) {
        WebElement e = el(css);
        e.clear();
        e.sendKeys(s);
    }

    void input(String n, String t) {
        set("input[name=" + n + "]", t);
    }

    void pick(String css, String s) {
        new Select(el(css)).selectByValue(s);
    }

    void click(String css) {
        el(css).click();
        if (!css.contains("reset") && !css.contains("cancel'") && !css.contains("force"))
            pause();
    }

    void pause() {
        try {
            Thread.sleep(380);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    void confirm() {
        new WebDriverWait(d, Duration.ofSeconds(3)).until(ExpectedConditions.alertIsPresent()).accept();
        pause();
        pause();
    }

    void has(String css, String... expects) {
        String got = txt(css);
        for (String s : expects)
            Assert.assertTrue(got.contains(s), "Không tìm thấy " + s + " tại " + css);
    }

    void login(String who) {
        d.manage().deleteAllCookies();
        go("/login");
        input("email", who + "@smartlocker.local");
        input("password", env.password);
        click("form[data-login] button[type=submit]");
        Assert.assertTrue(!url().contains("/login"));
    }

    void shot(String css, String id) throws Exception {
        Files.write(env.evidence.resolve(id + ".png"), el(css).getScreenshotAs(OutputType.BYTES));
    }

    String code(int minutes, int amount) {
        input("minutes", "" + minutes);
        click(show);
        Assert.assertTrue(value("input[name=amount]").equals("" + amount));
        click(submit);
        String pin = txt("[data-pin]");
        Assert.assertTrue(pin.matches("[0-9]{6}") && el(".qr-block img").isDisplayed());
        return pin;
    }

    void detail() {
        click("a[href*='/rentals/'].full");
    }

    void probe(String step, String expected) throws Exception {
        if (!url().endsWith("/admin/selenium")) go("/admin/selenium");
        input("step",step);
        Assert.assertTrue(value("input[name=step]").equals(step));
        el("button").click();
        pause();
        new WebDriverWait(d,Duration.ofSeconds(10)).ignoring(StaleElementReferenceException.class)
                .until(driver -> value("input[name=step]").isEmpty());
        String observed = txt("#result");
        Assert.assertEquals(observed, expected, "Đối chiếu " + step);
        Files.writeString(env.evidence.resolve("probes.txt"),step+" | "+observed+"\n",UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
    }

    void testValue(int id, String data, String expected) throws Exception {
        probe("rule:" + id + " " + data, expected);
    }

    String startBank(String path, String amount) {
        go(path);
        has(".receipt-total",amount);
        has(submit,"VietQR");
        click(submit);
        has(".receipt-total",amount);
        Assert.assertTrue(el(".payment-qr img").isDisplayed() && url().contains("/payments/"));
        return url();
    }

    void checkPending() {
        // Trang tự đồng bộ trạng thái. Không giữ WebElement của trang cũ khi chuyển hướng.
        new WebDriverWait(d, Duration.ofSeconds(18))
                .withMessage("Trang VietQR vẫn đang chờ xác nhận")
                .until(driver -> Boolean.TRUE.equals(d.executeScript("""
                    return document.readyState === 'complete'
                        && !!document.querySelector('main')
                        && !document.querySelector('[data-payment-status]');
                    """)));
    }

    String paidNow(Browser admin, int locker) throws Exception {
        startBank("/reserve?locker=" + locker + "&mode=now&minutes=60","10.000");
        admin.probe("paid","PAID");
        checkPending();
        String pin=txt("[data-pin]");
        Assert.assertTrue(pin.matches("[0-9]{6}"));
        detail();
        has(status,"Đang thuê");
        return pin;
    }
}
