package vn.smartlocker.dao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import vn.smartlocker.model.BankPayment;

@Repository
public class BankPaymentDao {
    private static final String SELECT = "SELECT *, COALESCE(duration_minutes, hours * 60) AS booking_minutes FROM dbo.BankPayments ";
    private static final RowMapper<BankPayment> PAYMENT = (rs, row) -> new BankPayment(
            rs.getLong("order_code"), rs.getInt("user_id"), rs.getInt("locker_id"),
            rs.getString("checkout_token"), rs.getObject("start_time", LocalDateTime.class),
            rs.getObject("expires_at", LocalDateTime.class), rs.getInt("booking_minutes"), rs.getBoolean("immediate"),
            rs.getLong("amount"), rs.getBigDecimal("hourly_rate"), rs.getBigDecimal("overdue_rate"),
            rs.getString("provider_link"), rs.getString("qr_payload"), rs.getObject("paid_amount", Long.class),
            rs.getObject("booking_id", Integer.class), rs.getString("state"));

    private final JdbcTemplate db;

    public BankPaymentDao(JdbcTemplate db) { this.db = db; }

    public Optional<BankPayment> find(long code) {
        return db.query(SELECT + "WHERE order_code = ?", PAYMENT, code).stream().findFirst();
    }

    public Optional<BankPayment> byRequest(int user, int locker, String requestId) {
        return db.query(SELECT + "WHERE user_id = ? AND locker_id = ? AND checkout_token = ?",
                PAYMENT, user, locker, requestId).stream().findFirst();
    }

    public List<BankPayment> awaiting(int user) {
        return db.query(SELECT + "WHERE user_id = ? AND state IN ('PENDING','REVIEW') ORDER BY expires_at DESC",
                PAYMENT, user);
    }

    public List<BankPayment> review() {
        return db.query(SELECT + "WHERE state = 'REVIEW' ORDER BY expires_at DESC", PAYMENT);
    }

    public List<BankPayment> expired(LocalDateTime now) {
        return db.query(SELECT + "WHERE state = 'PENDING' AND expires_at <= ? ORDER BY expires_at", PAYMENT, now);
    }

    public boolean held(int locker) {
        return exists("locker_id = ? AND active = 1", locker);
    }

    public boolean bankBooking(int booking) {
        return exists("booking_id = ?", booking);
    }

    private boolean exists(String predicate, int id) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT CAST(CASE WHEN EXISTS ("
                + "SELECT 1 FROM dbo.BankPayments WHERE " + predicate + ") THEN 1 ELSE 0 END AS bit)",
                Boolean.class, id));
    }

    public void insert(BankPayment payment) {
        db.update("""
                INSERT dbo.BankPayments (order_code, user_id, locker_id, checkout_token, start_time, expires_at,
                    hours, duration_minutes, immediate, amount, hourly_rate, overdue_rate, state, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', 1)
                """, payment.code(), payment.user(), payment.locker(), payment.requestId(), payment.start(),
                payment.expires(), (payment.minutes() + 59) / 60, payment.minutes(), payment.immediate(), payment.amount(),
                payment.rate(), payment.overdueRate());
    }

    public void attached(long code, String link, String qr) {
        db.update("UPDATE dbo.BankPayments SET provider_link = ?, qr_payload = ? WHERE order_code = ?",
                link, qr, code);
    }

    public void finish(long code, String state, long paid, Integer booking) {
        db.update("""
                UPDATE dbo.BankPayments SET state = ?, paid_amount = ?, booking_id = ?, active = 0, qr_payload = NULL
                WHERE order_code = ? AND state = 'PENDING'
                """, state, paid, booking, code);
    }
}
