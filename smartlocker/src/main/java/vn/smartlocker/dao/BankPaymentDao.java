package vn.smartlocker.dao;

import org.springframework.context.ApplicationEventPublisher;
import vn.smartlocker.config.LockerSocket.Change;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import vn.smartlocker.model.BankPayment;
import vn.smartlocker.model.Models.PaymentType;

@Repository
public class BankPaymentDao {
    private static final String SELECT = "SELECT *, COALESCE(duration_minutes, hours * 60) AS booking_minutes FROM dbo.BankPayments ";
    private static final RowMapper<BankPayment> PAYMENT = (rs, row) -> new BankPayment(
            rs.getLong("order_code"), rs.getInt("user_id"), rs.getInt("locker_id"),
            rs.getString("checkout_token"), rs.getObject("start_time", LocalDateTime.class),
            rs.getObject("expires_at", LocalDateTime.class), rs.getInt("booking_minutes"), rs.getBoolean("immediate"),
            rs.getLong("amount"), rs.getBigDecimal("hourly_rate"), rs.getBigDecimal("overdue_rate"),
            rs.getString("provider_link"), rs.getString("qr_payload"), rs.getObject("paid_amount", Long.class),
            rs.getObject("booking_id", Integer.class), rs.getString("state"),
            PaymentType.valueOf(rs.getString("purpose")), rs.getObject("target_booking_id", Integer.class));

    private final JdbcTemplate db;

    private final ApplicationEventPublisher events;

    public BankPaymentDao(JdbcTemplate db, ApplicationEventPublisher events) {
        this.db = db;
        this.events = events;
    }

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

    public Optional<BankPayment> openCharge(int booking) {
        return db.query(SELECT + """
                WHERE target_booking_id = ? AND state IN ('PENDING','REVIEW')
                ORDER BY CASE WHEN purpose = 'OVERDUE' THEN 0 ELSE 1 END, expires_at DESC
                """,
                PAYMENT, booking).stream().findFirst();
    }

    public List<BankPayment> toReconcile(LocalDateTime now) {
        return db.query(SELECT + "WHERE state = 'PENDING' AND (target_booking_id IS NOT NULL OR expires_at <= ?) ORDER BY expires_at",
                PAYMENT, now);
    }

    public boolean held(int locker) {
        return exists("locker_id = ? AND active = 1", locker);
    }

    public boolean bankBooking(int booking) {
        return exists("booking_id = ? AND purpose = 'RENTAL' AND state = 'BOOKED'", booking);
    }

    private boolean exists(String predicate, int id) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT CAST(CASE WHEN EXISTS ("
                + "SELECT 1 FROM dbo.BankPayments WHERE " + predicate + ") THEN 1 ELSE 0 END AS bit)",
                Boolean.class, id));
    }

    public void insert(BankPayment payment) {
        events.publishEvent(new Change());
        db.update("""
                INSERT dbo.BankPayments (order_code, user_id, locker_id, checkout_token, start_time, expires_at,
                    hours, duration_minutes, immediate, amount, hourly_rate, overdue_rate, state, active,
                    purpose, target_booking_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, ?, ?)
                """, payment.code(), payment.user(), payment.locker(), payment.requestId(), payment.start(),
                payment.expires(), payment.hours(), payment.minutes(), payment.immediate(), payment.amount(),
                payment.rate(), payment.overdueRate(), payment.purpose() != PaymentType.OVERDUE,
                payment.purpose().name(), payment.targetBooking());
    }

    public void attached(long code, String link, String qr) {
        db.update("UPDATE dbo.BankPayments SET provider_link = ?, qr_payload = ? WHERE order_code = ?",
                link, qr, code);
    }

    public void finish(long code, String state, long paid, Integer booking) {
        events.publishEvent(new Change());
        db.update("""
                UPDATE dbo.BankPayments SET state = ?, paid_amount = ?, booking_id = ?, active = 0, qr_payload = NULL
                WHERE order_code = ? AND state = 'PENDING'
                """, state, paid, booking, code);
    }
}
