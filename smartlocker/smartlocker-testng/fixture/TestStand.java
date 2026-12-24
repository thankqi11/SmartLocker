package vn.smartlocker.selenium;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import vn.smartlocker.service.*;
import vn.smartlocker.model.Models.*;
import java.math.BigDecimal;

// Added to the disposable WAR only. The normal admin role and CSRF checks still apply.
@RestController
@Profile("selenium-local")
@RequestMapping("/admin/selenium")
public class TestStand implements DisposableBean {
    private static final LocalDate day = LocalDate.parse(System.getenv("SL_TEST_DAY"));
    private static volatile LocalDateTime fixed;
    private static volatile boolean bankMode;
    private static HttpServer server;
    private static final Map<String, Request> requests = new ConcurrentHashMap<>();
    private static volatile Request latest;
    private final JdbcTemplate db;
    private final ExpiryJob expiry;
    private final LockerService lockers;

    public TestStand(JdbcTemplate db, ExpiryJob expiry, LockerService lockers) {
        this.db = db;
        this.expiry = expiry;
        this.lockers = lockers;
    }

    @Bean @Primary
    public static AppTime controlledTime() {
        return new AppTime("Asia/Ho_Chi_Minh") {
            @Override public LocalDateTime now() {
                var local = fixed;
                return utc(local == null ? day.minusDays(2).atTime(10, 0) : local);
            }
            @Override public LocalDate today() { return localDay(now()); }
            @Override public long clockMillis() { return now().toInstant(ZoneOffset.UTC).toEpochMilli(); }
            @Override public String clockDisplay() {
                return localDateTime(now()).format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            }
        };
    }

    static class Request {
        final long code, amount;
        final String id;
        volatile String status = "PENDING";
        Request(long code, long amount) {
            this.code = code;
            this.amount = amount;
            id = "local-" + code;
        }
    }

    // Only the provider is simulated. PayOsClient sends the real HTTP requests and
    // validates its responses. The QR payload has currency and amount, no account.
    @Bean @Primary
    public static PayOsClient localProvider() throws Exception {
        var mapper = new ObjectMapper();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v2/payment-requests", x -> {
            try (x) {
                Map<String,Object> data;
                if ("POST".equals(x.getRequestMethod())) {
                    var body = mapper.readTree(x.getRequestBody());
                    Request r = new Request(body.path("orderCode").asLong(),body.path("amount").asLong());
                    requests.put(r.id,r);
                    latest = r;
                    String text = Long.toString(r.amount);
                    String qr = "530370454" + String.format(Locale.ROOT,"%02d",text.length()) + text;
                    data = Map.of("orderCode",r.code,"amount",r.amount,"currency","VND","qrCode",qr,
                            "paymentLinkId",r.id);
                } else {
                    String path = x.getRequestURI().getPath();
                    Request r = requests.get(path.substring(path.lastIndexOf('/')+1));
                    if (r == null) { x.sendResponseHeaders(404,-1); return; }
                    String status = r.status;
                    long paid = status.equals("PAID") ? r.amount : status.equals("SHORT") ? 9000 : 0;
                    if (status.equals("SHORT")) status = "PAID";
                    data = Map.of("id",r.id,"amount",r.amount,"orderCode",r.code,"amountPaid",paid,
                            "amountRemaining",r.amount-paid,"status",status);
                }
                var bytes = mapper.writeValueAsBytes(Map.of("code","00","data",data));
                x.getResponseHeaders().set("Content-Type","application/json");
                x.sendResponseHeaders(200,bytes.length);
                x.getResponseBody().write(bytes);
            }
        });
        server.start();
        String local = UUID.randomUUID().toString();
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        return new PayOsClient("payos",local,local,local,uri) {
            @Override public boolean enabled() { return bankMode; }
            @Override public boolean ready() { return bankMode && super.ready(); }
        };
    }
    @Override public void destroy() { if (server != null) server.stop(0); }

    @GetMapping(produces="text/html;charset=UTF-8")
    public String home(CsrfToken csrf) { return view(csrf,"Ready"); }

    @PostMapping(produces="text/html;charset=UTF-8")
    public String run(CsrfToken csrf, @RequestParam("step") String step) {
        return view(csrf, command(step));
    }
    private String view(CsrfToken csrf, String result) {
        return "<!doctype html><meta charset=utf-8><title>SmartLocker Selenium</title><h2>SmartLocker · Bản thử</h2>"
                + "<form method=post><input type=hidden name='_csrf' value='" + csrf.getToken()
                + "'><input name=step><button>Kiểm tra</button></form><pre id=result>" + result + "</pre>";
    }
    private String sql(String query) { return db.queryForObject(query, String.class); }

    // Fixed probes only. The test program compares actual rows against expectations.
    // Kiểm tra hàm của ứng dụng đang chạy trong WAR bằng trang thử có xác thực.
    String calc(String term) {
        var time = new AppTime("Asia/Ho_Chi_Minh") {
            public LocalDateTime now() {
                return LocalDateTime.of(2026, 12, 14, 0, 0);
            }
        };
        var svc = new BookingService(null, null, null, time, null);
        var e = LocalDateTime.of(2026, 11, 29, 16, 2, 24, 11000000);
        var b = new Booking(2004, 1003, null, null, 102, "A-02", "Bãi biển Quy Nhơn", "M", e.minusMinutes(60),
                e, null, new BigDecimal("15000"), new BigDecimal("15000"), new BigDecimal("20000"),
                BookingStatus.OVERDUE);
        String op = term.substring(0, 2), data = term.substring(3);
        try {
            return switch (op) {
            case "21" -> AccountService.validEmail(data);
            case "22" -> {
                AccountService.validPassword(data);
                yield "accepted";
            }
            case "23" -> {
                var slot = svc.slot("now", null, Integer.parseInt(data));
                yield Long.toString(Duration.between(slot.start(), slot.end()).toMinutes());
            }
            case "24" -> {
                var slot = svc.slot("scheduled", LocalDateTime.parse(data), 10);
                yield slot.start() + " " + slot.end();
            }
            case "25" -> svc.overdueFee(b, e.plusMinutes(Integer.parseInt(data))).toPlainString();
            case "36" -> String.valueOf(svc.canForce(b, e.plusMinutes(Integer.parseInt(data))));
            default -> "invalid";
            };
        } catch (BusinessException error) {
            return "rejected";
        }
    }

    String command(String step) {
        if (step.startsWith("rule:")) return calc(step.substring(5));
        switch (step) {
        case "extraLate": fixed=day.atTime(18,16); return "18:16";
        case "shortPaid": latest.status="SHORT"; return "9000";
        case "charge":
            return db.queryForObject("""
                SELECT CONCAT(purpose,':',state,':',amount,':',COALESCE(paid_amount,0),':',
                    IIF(booking_id=target_booking_id,1,0))
                FROM BankPayments WHERE order_code=? AND target_booking_id IS NOT NULL
                """,String.class,latest.code);
        case "A13":
        case "A14":
            String value = db.queryForObject("""
                SELECT CONCAT(b.status,':',DATEDIFF(minute,b.start_time,b.end_time),':',CONVERT(int,b.total_amount),':',
                    (SELECT COUNT(*) FROM BookingExtensions WHERE booking_id=b.booking_id),':',
                    (SELECT CONVERT(int,COALESCE(SUM(amount),0)) FROM Payments WHERE booking_id=b.booking_id AND payment_type='EXTENSION'),':',
                    (SELECT CONVERT(int,COALESCE(SUM(amount),0)) FROM Payments WHERE booking_id=b.booking_id AND payment_type='OVERDUE'),':',
                    l.status,':',(SELECT COUNT(*) FROM AccessCodes WHERE booking_id=b.booking_id AND revoked_at IS NULL))
                FROM Bookings b JOIN Lockers l ON l.locker_id=b.locker_id WHERE b.locker_id=?
                """,String.class,step.equals("A13")?113:114);
            if (step.equals("A13") && fixed.equals(day.atTime(18,16))) {
                return value.replaceFirst("^(OPENED|OVERDUE):","IN_USE:");
            }
            return value;
        case "noQr": return sql("SELECT COUNT(*) FROM BankPayments WHERE locker_id=113 AND purpose='OVERDUE'");
        case "renewal":
            return sql("""
                SELECT CONCAT((SELECT COUNT(*) FROM Payments WHERE booking_id=b.booking_id AND payment_type='EXTENSION'),':',
                    (SELECT COUNT(*) FROM AccessCodes WHERE booking_id=b.booking_id AND expires_at=b.end_time AND revoked_at IS NULL),':',
                    (SELECT COUNT(*) FROM AccessLogs WHERE booking_id=b.booking_id AND action='EXTENSION'))
                FROM Bookings b WHERE locker_id=113
                """);
        case "closed":
            return sql("""
                SELECT CONCAT((SELECT COUNT(*) FROM Payments WHERE booking_id=b.booking_id AND payment_type='OVERDUE'),':',
                    (SELECT COUNT(*) FROM AccessLogs WHERE booking_id=b.booking_id AND action='CHECK_OUT'),':',
                    (SELECT CONVERT(int,SUM(amount)) FROM Payments WHERE booking_id=b.booking_id))
                FROM Bookings b WHERE locker_id=113
                """);
        case "A16charges": return sql("SELECT COUNT(*) FROM BankPayments WHERE locker_id=116 AND purpose<>'RENTAL'");
        case "onTime":
            return sql("""
                SELECT CONCAT(COUNT(*),':',CONVERT(int,SUM(amount)),':',b.status)
                FROM Payments p JOIN Bookings b ON p.booking_id=b.booking_id
                WHERE b.locker_id=116 AND b.user_id=1003 GROUP BY b.status
                """);

        case "archive":
            try {
                lockers.archiveAll(List.of(128,131));
                return "accepted";
            } catch (BusinessException e) {
                return e.getMessage() + " " + sql("SELECT CONCAT(COUNT(*),':',(SELECT status FROM Bookings WHERE booking_id=1)) FROM Lockers WHERE locker_id IN (128,131) AND archived=0");
            }
        case "initial":
            return sql("""
                SELECT CONCAT(COUNT(*),':',SUM(IIF(status='OVERDUE',1,0)),':',SUM(IIF(status='COMPLETED',1,0)),
                    ':',(SELECT COUNT(*) FROM Lockers WHERE locker_id=132 AND locker_code='B-12' AND cabinet_position=6 AND archived=0),
                    ':',(SELECT COUNT(*) FROM Users WHERE user_id=1003 AND user_role='CUSTOMER')) FROM Bookings
                """);
        case "historical":
            return sql("""
                SELECT CONCAT(COUNT(*),':',SUM(bp.paid_amount),':',
                        (SELECT COUNT(*) FROM Payments WHERE booking_id<=3003 AND payment_type='RENTAL'),':',
                        (SELECT CONVERT(int,SUM(amount)) FROM Payments WHERE booking_id<=3003 AND payment_type='RENTAL'))
                FROM BankPayments bp JOIN Payments p ON bp.booking_id=p.booking_id
                JOIN Bookings b ON b.booking_id=bp.booking_id AND b.locker_id=bp.locker_id
                WHERE bp.state='BOOKED' AND bp.booking_id IN (2004,2005,3003) AND bp.paid_amount=p.amount
                  AND p.payment_type='RENTAL' AND p.status='SUCCESS'
                """);
        case "hidden":
            return sql("""
                SELECT CONCAT(l.archived,':',b.status,':',COUNT(*),':',SUM(IIF(p.payment_type='REFUND',1,0)),':',
                    CONVERT(int,SUM(IIF(p.payment_type='REFUND',-p.amount,p.amount)))) FROM Lockers l
                JOIN Bookings b ON b.locker_id=l.locker_id JOIN Payments p ON p.booking_id=b.booking_id
                WHERE l.locker_id=130 GROUP BY l.archived,b.status
                """);
        case "race":
            return sql("""
                SELECT CONCAT(COUNT(DISTINCT b.booking_id),':',COUNT(p.payment_id),':',CONVERT(int,SUM(p.amount)))
                FROM Bookings b LEFT JOIN Payments p ON p.booking_id=b.booking_id WHERE b.locker_id=115
                """);
        case "late":
            fixed = LocalDateTime.of(2026,11,27,0,34,38,791000000);
            return "00:34:38.791";
        case "fee":
            return sql("""
                SELECT CONCAT(b.status,':',DATEDIFF(second,b.end_time,b.closed_at),':',COUNT(*),':',
                    CONVERT(int,SUM(p.amount)),':',(SELECT status FROM Lockers WHERE locker_id=128))
                FROM Bookings b JOIN Payments p ON p.booking_id=b.booking_id AND p.payment_type='OVERDUE'
                WHERE b.booking_id=1 GROUP BY b.status,b.end_time,b.closed_at
                """);
        case "bank": fixed=day.atTime(16,0); bankMode=true; return "16:00";
        case "expire": fixed=day.atTime(16,11); latest.status="EXPIRED"; return "16:11";
        case "paid": latest.status="PAID"; return "PAID";
        case "evening": fixed=day.atTime(20,20); return "20:20";
        case "latePaid": fixed=day.atTime(21,28); latest.status="PAID"; return "21:28";
        case "bankState":
            return db.queryForObject("""
                SELECT CONCAT(bp.state,':',COALESCE(bp.paid_amount,0),':',bp.active,':',
                    (SELECT COUNT(*) FROM Bookings b WHERE b.checkout_token=bp.checkout_token),':',
                    (SELECT COUNT(*) FROM Payments p WHERE p.booking_id=bp.booking_id),':',
                    (SELECT COUNT(*) FROM AccessCodes c JOIN Bookings b ON b.booking_id=c.booking_id
                     WHERE b.checkout_token=bp.checkout_token),':',COALESCE(
                    (SELECT CONVERT(int,SUM(p.amount)) FROM Payments p WHERE p.booking_id=bp.booking_id),0))
                FROM BankPayments bp WHERE bp.order_code=?
                """,String.class,latest.code);
        case "before": fixed=day.atTime(21,26); return "21:26";
        case "job": fixed=day.atTime(21,28); expiry.updateExpiredRentals(); return "21:28";
        case "noshow":
            return sql("""
                SELECT CONCAT(b.status,':',IIF(b.opened_at IS NULL,0,1),':',
                    (SELECT COUNT(*) FROM AccessLogs l WHERE l.booking_id=b.booking_id AND action='NO_SHOW'),':',
                    (SELECT COUNT(*) FROM AccessLogs l WHERE l.booking_id=b.booking_id AND action='OVERDUE'))
                FROM Bookings b WHERE locker_id=115
                """);
        case "force":
            return sql("""
                SELECT CONCAT(b.status,':',COUNT(*)) FROM Bookings b JOIN AccessLogs l ON l.booking_id=b.booking_id
                WHERE b.booking_id=2004 AND l.action='FORCE_CHECKOUT' AND l.actor_id=1
                  AND l.detail=N'Đơn 2004 quá hạn trên 24 giờ' GROUP BY b.status
                """);
        case "reset": bankMode=false; fixed=null; return "reset";
        default: throw new IllegalArgumentException();
        }
    }
}
