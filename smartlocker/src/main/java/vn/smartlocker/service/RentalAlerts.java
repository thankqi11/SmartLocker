package vn.smartlocker.service;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.Booking;

@Service
public class RentalAlerts {
    private final JdbcTemplate db;
    private final AppTime time;
    private final BookingDao bookings;
    private final LockerDao lockers;
    private final WebPush push;
    private final JavaMailSenderImpl mail = new JavaMailSenderImpl();
    private final String sender;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean();

    public RentalAlerts(JdbcTemplate db, AppTime time, BookingDao bookings, LockerDao lockers, WebPush push,
            @Value("${SMARTLOCKER_SMTP_HOST:}") String host, @Value("${SMARTLOCKER_SMTP_PORT:587}") int port,
            @Value("${SMARTLOCKER_SMTP_USER:}") String user, @Value("${SMARTLOCKER_SMTP_PASSWORD:}") String password,
            @Value("${SMARTLOCKER_SMTP_TLS:true}") boolean tls, @Value("${SMARTLOCKER_MAIL_FROM:}") String from) {
        this.db = db;
        this.time = time;
        this.bookings = bookings;
        this.lockers = lockers;
        this.push = push;
        this.sender = from.isBlank() ? user : from;
        mail.setHost(host);
        mail.setPort(port);
        mail.setDefaultEncoding("UTF-8");
        if (!user.isBlank()) {
            mail.setUsername(user);
            mail.setPassword(password);
        }
        var props = mail.getJavaMailProperties();
        props.setProperty("mail.smtp.auth", Boolean.toString(!user.isBlank()));
        props.setProperty("mail.smtp.starttls.enable", Boolean.toString(tls));
        props.setProperty("mail.smtp.starttls.required", Boolean.toString(tls));
        props.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        for (String key : new String[]{"connectiontimeout", "timeout", "writetimeout"})
            props.setProperty("mail.smtp." + key, "6000");
    }

    public boolean mailReady() { return !mail.getHost().isBlank() && !sender.isBlank(); }

    public record Settings(String email, boolean subscribed) {}
    public Settings settings(int id) {
        return db.query("SELECT email, endpoint FROM dbo.RentalAlerts WHERE booking_id=?",
                (rs,i) -> new Settings(rs.getString(1), rs.getString(2) != null), id)
                .stream().findFirst().orElse(new Settings(null, false));
    }

    @Transactional
    public void configure(Booking booking, String channel, boolean enable, String email,
                          String endpoint, String key, String auth) {
        int id = booking.id();
        lockers.lock(booking.lockerId()).orElseThrow();
        var current = bookings.find(id).orElseThrow();
        if (enable && (!current.status().ongoing() || !time.now().isBefore(current.end())))
            throw new BusinessException("Đơn thuê đã hết giờ.");
        db.update("""
                IF NOT EXISTS (SELECT 1 FROM dbo.RentalAlerts WITH (UPDLOCK,HOLDLOCK) WHERE booking_id=?)
                INSERT dbo.RentalAlerts(booking_id) VALUES(?)
                """, id, id);
        if ("email".equals(channel)) {
            if (enable && (!mailReady() || email.length() > 254))
                throw new BusinessException("Chưa thể bật thông báo email.");
            db.update("UPDATE dbo.RentalAlerts SET email=? WHERE booking_id=?",
                    enable ? AccountService.validEmail(email) : null, id);
        } else if ("push".equals(channel)) {
            if (enable) push.validate(endpoint, key, auth);
            db.update("UPDATE dbo.RentalAlerts SET endpoint=?,client_key=?,auth_key=? WHERE booking_id=?",
                    enable ? endpoint : null, enable ? key : null, enable ? auth : null, id);
        } else throw new BusinessException("Kênh nhận thông báo không hợp lệ.");
    }

    @PreDestroy
    public void stop() { worker.shutdownNow(); }

    // Network I/O must never delay expiry, locker reassignment or payment reconciliation.
    @Scheduled(fixedDelay=20000, initialDelay=6000)
    public void poll() {
        if (!busy.compareAndSet(false, true)) return;
        worker.submit(() -> {
            try {
                db.update("""
                        DELETE r FROM dbo.RentalAlerts r JOIN dbo.Bookings b ON r.booking_id=b.booking_id
                        WHERE b.status NOT IN ('CONFIRMED','OPENED') OR b.end_time<=?
                        """, time.now());
                for (int id : db.queryForList("SELECT booking_id FROM dbo.RentalAlerts WHERE email IS NOT NULL OR endpoint IS NOT NULL", Integer.class)) {
                    for (boolean browser : new boolean[]{true, false}) {
                        try { deliver(id, browser); }
                        catch (Exception e) {
                            LoggerFactory.getLogger(getClass()).warn("Alert {} failed for booking {} ({})",
                                    browser ? "push" : "email", id, e.getClass().getSimpleName());
                        }
                    }
                }
            } catch (RuntimeException ex) {
                LoggerFactory.getLogger(getClass()).error("Reminder scan failed", ex);
            } finally { busy.set(false); }
        });
    }

    private void deliver(int id, boolean browser) throws Exception {
        String channel = browser ? "push" : "email";
        String address = browser ? "endpoint" : "email";
        var rows = db.queryForList("""
                SELECT r.*, e.log_id, e.detail FROM dbo.RentalAlerts r OUTER APPLY (
                  SELECT TOP 1 log_id,detail FROM dbo.AccessLogs
                  WHERE booking_id=r.booking_id AND action IN ('REASSIGNED','WAIT_LOCKER','READY_AGAIN')
                  ORDER BY log_id DESC) e WHERE r.booking_id=?
                """, id);
        if (rows.isEmpty()) return;
        var row = rows.get(0);
        String destination = (String)row.get(address);
        if (destination == null || (!browser && !mailReady())) return;
        var b = bookings.find(id).orElseThrow();
        var now = time.now();
        if (!b.status().ongoing() || !now.isBefore(b.end())) return;
        long seconds = Duration.between(now, b.end()).toSeconds();
        String due = b.end() + (seconds <= 600 ? "-10" : "-30");
        boolean remind = !now.isBefore(b.start()) && seconds <= 1800 && !due.equals(row.get(channel + "_sent"));
        Integer event = (Integer)row.get("log_id");
        boolean changed = event != null && event > (Integer)row.get(channel + "_event");
        if (!remind && !changed) return;
        String body = "Đơn #" + id + " · Ngăn " + b.locker() + ". "
                + (changed ? row.get("detail") + " " : "") + "Hạn trả " + time.display(b.end()) + ". "
                + (remind ? "Vui lòng trả tủ đúng giờ để tránh phí quá hạn." : "");
        if (browser) {
            int status = push.send(destination, (String)row.get("client_key"), (String)row.get("auth_key"),
                    id, body, (int)Math.min(300, seconds));
            if (status == 404 || status == 410) {
                db.update("UPDATE dbo.RentalAlerts SET endpoint=NULL,client_key=NULL,auth_key=NULL WHERE booking_id=? AND endpoint=?", id, destination);
                return;
            }
            if (status < 200 || status >= 300) throw new IllegalStateException("Push rejected");
        } else {
            var letter = new SimpleMailMessage();
            letter.setFrom(sender);
            letter.setTo(destination);
            letter.setSubject(changed ? "SmartLocker · Cập nhật ngăn tủ" : "SmartLocker · Sắp hết giờ thuê");
            letter.setText(body);
            mail.send(letter);
        }
        db.update("UPDATE dbo.RentalAlerts SET " + channel + "_sent=?, " + channel
                        + "_event=? WHERE booking_id=? AND " + address + "=?",
                remind ? due : row.get(channel + "_sent"), changed ? event : row.get(channel + "_event"), id, destination);
    }
}
