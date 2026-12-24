package vn.smartlocker.dao;

import org.springframework.context.ApplicationEventPublisher;
import vn.smartlocker.config.LockerSocket.Change;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import vn.smartlocker.model.Models.*;

@Repository
public class BookingDao {
    private static final String SELECT = """
            SELECT b.*, u.full_name, u.email FROM dbo.Bookings b
            JOIN dbo.Users u ON u.user_id = b.user_id
            """;
    private static final String OVERLAPPING_PERIODS = """
            FROM dbo.Bookings WHERE locker_id = ?
            AND status IN ('CONFIRMED','OPENED','OVERDUE') AND start_time < ? AND end_time > ?
            """;
    private static final RowMapper<Booking> BOOKING = (rs, row) -> new Booking(
            rs.getInt("booking_id"), rs.getInt("user_id"), rs.getString("full_name"), rs.getString("email"),
            rs.getInt("locker_id"), rs.getString("locker_code"), rs.getString("area_name"),
            rs.getString("locker_size"), date(rs, "start_time"), date(rs, "end_time"), date(rs, "closed_at"),
            rs.getBigDecimal("total_amount"), rs.getBigDecimal("hourly_rate"), rs.getBigDecimal("overdue_rate"),
            BookingStatus.valueOf(rs.getString("status")));

    private final JdbcTemplate db;

    private final ApplicationEventPublisher events;

    public BookingDao(JdbcTemplate db, ApplicationEventPublisher events) {
        this.db = db;
        this.events = events;
    }

    // Only events of the active rental determine the simulated door position.
    public java.util.Map<Integer,Long> openDoors(int cabinet) {
        return db.query("""
                SELECT b.locker_id, e.log_id FROM dbo.Bookings b
                JOIN dbo.Lockers l ON l.locker_id = b.locker_id
                CROSS APPLY (SELECT TOP 1 action, log_id FROM dbo.AccessLogs
                    WHERE booking_id = b.booking_id AND action IN ('DOOR_OPEN','PICKUP','DOOR_CLOSE')
                    ORDER BY log_id DESC) e
                WHERE l.cabinet_id = ? AND b.status IN ('OPENED','OVERDUE') AND e.action IN ('DOOR_OPEN','PICKUP')
                """, rs -> {
                    var doors = new java.util.HashMap<Integer,Long>();
                    while (rs.next()) doors.put(rs.getInt(1), rs.getLong(2));
                    return doors;
                }, cabinet);
    }

    public boolean hasEvent(int booking, String action) {
        return exists("SELECT 1 FROM dbo.AccessLogs WHERE booking_id = ? AND action = ?", booking, action);
    }

    public java.util.Set<Integer> pickupDoors(int cabinet) {
        return new java.util.HashSet<>(db.queryForList("""
                SELECT b.locker_id FROM dbo.Bookings b JOIN dbo.Lockers l ON l.locker_id=b.locker_id
                WHERE l.cabinet_id=? AND b.status IN ('OPENED','OVERDUE')
                AND EXISTS (SELECT 1 FROM dbo.AccessLogs a WHERE a.booking_id=b.booking_id AND a.action='PICKUP')
                """, Integer.class, cabinet));
    }

    public Optional<Booking> inUse(int locker) {
        return db.query(SELECT + " WHERE b.locker_id = ? AND b.status IN ('OPENED','OVERDUE')",
                BOOKING, locker).stream().findFirst();
    }

    public Optional<Booking> atDoor(int locker, LocalDateTime now) {
        return db.query(SELECT + """
                WHERE b.locker_id = ? AND b.status IN ('OPENED','CONFIRMED')
                AND b.start_time <= ? AND b.end_time > ?
                ORDER BY CASE WHEN b.status='OPENED' THEN 0 ELSE 1 END, b.start_time
                """, BOOKING, locker, now.plusMinutes(15), now).stream().findFirst();
    }

    public Optional<Booking> find(int id) {
        return db.query(SELECT + " WHERE b.booking_id = ?", BOOKING, id).stream().findFirst();
    }

    public Optional<Booking> byCheckoutToken(String token, int user, int locker) {
        // A repeated checkout can still contain the original door after reassignment.
        return db.query(SELECT + """
                WHERE b.checkout_token = ? AND b.user_id = ? AND (b.locker_id = ? OR EXISTS (
                    SELECT 1 FROM dbo.AccessLogs e WHERE e.booking_id=b.booking_id AND e.action='REASSIGNED'))
                """, BOOKING, token, user, locker)
                .stream().findFirst();
    }

    public String assignmentNotice(int booking) {
        return db.queryForList("""
                SELECT TOP 1 detail FROM dbo.AccessLogs WHERE booking_id = ?
                AND action IN ('REASSIGNED','WAIT_LOCKER','READY_AGAIN') ORDER BY log_id DESC
                """, String.class, booking).stream().findFirst().orElse("");
    }

    public List<Booking> forCustomer(int user) {
        return db.query(SELECT + " WHERE b.user_id = ? ORDER BY b.booking_id DESC", BOOKING, user);
    }

    public List<Booking> forAdmin(String status) {
        if (status.isEmpty()) {
            return db.query(SELECT + " ORDER BY b.booking_id DESC", BOOKING);
        }
        return db.query(SELECT + " WHERE b.status = ? ORDER BY b.booking_id DESC", BOOKING, status);
    }

    public boolean overlaps(int locker, int except, LocalDateTime start, LocalDateTime end) {
        return exists("SELECT 1 " + OVERLAPPING_PERIODS + " AND booking_id <> ?", locker, end, start, except);
    }

    public List<BookingWindow> overlappingPeriods(int locker, LocalDateTime start, LocalDateTime end) {
        return db.query("SELECT start_time, end_time " + OVERLAPPING_PERIODS + " ORDER BY start_time",
                (rs, row) -> new BookingWindow(date(rs, "start_time"), date(rs, "end_time")), locker, end, start);
    }

    public boolean occupiedOrClaimable(int locker, int except, LocalDateTime now) {
        return exists("""
                SELECT 1 FROM dbo.Bookings WHERE locker_id = ? AND booking_id <> ?
                AND (status IN ('OPENED','OVERDUE') OR
                     (status = 'CONFIRMED' AND start_time <= ? AND end_time > ?))
                """, locker, except, now, now);
    }

    public boolean ongoing(int locker, LocalDateTime now) {
        return exists("""
                SELECT 1 FROM dbo.Bookings WHERE locker_id = ?
                AND (status IN ('OPENED','OVERDUE') OR (status = 'CONFIRMED' AND end_time > ?))
                """, locker, now);
    }

    public int insert(int user, Locker locker, String token, LocalDateTime start, LocalDateTime end,
                      LocalDateTime now, BigDecimal amount, BigDecimal rate, BigDecimal overdue, BookingStatus status) {
        return db.queryForObject("""
                INSERT dbo.Bookings (user_id, locker_id, checkout_token, locker_code, area_name, locker_size,
                    start_time, end_time, created_at, opened_at, hourly_rate, overdue_rate, total_amount, status)
                OUTPUT INSERTED.booking_id
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Integer.class, user, locker.id(), token, locker.code(), locker.area(), locker.size(),
                start, end, now, status == BookingStatus.OPENED ? now : null, rate, overdue,
                amount, status.name());
    }

    public void opened(int booking, LocalDateTime now) {
        db.update("""
                UPDATE dbo.Bookings SET status = 'OPENED', opened_at = COALESCE(opened_at, ?)
                WHERE booking_id = ?
                """, now, booking);
    }

    public void close(int booking, BookingStatus status, LocalDateTime now) {
        db.update("UPDATE dbo.Bookings SET status = ?, closed_at = ? WHERE booking_id = ?",
                status.name(), now, booking);
        revoke(booking, now);
    }

    public void addCode(int booking, String pinHash, String qrHash, LocalDateTime expiry) {
        db.update("""
                INSERT dbo.AccessCodes (booking_id, otp_hash, qr_token_hash, expires_at)
                VALUES (?, ?, ?, ?)
                """, booking, pinHash, qrHash, expiry);
    }

    public Optional<AccessCode> code(int booking) {
        return db.query("""
                SELECT code_id, otp_hash, qr_token_hash, expires_at, failed_attempts
                FROM dbo.AccessCodes WHERE booking_id = ? AND revoked_at IS NULL
                """, (rs, row) -> new AccessCode(rs.getInt(1), rs.getString(2), rs.getString(3),
                date(rs, "expires_at"), rs.getInt(5)), booking).stream().findFirst();
    }

    public void revoke(int booking, LocalDateTime now) {
        db.update("UPDATE dbo.AccessCodes SET revoked_at = ? WHERE booking_id = ? AND revoked_at IS NULL",
                now, booking);
    }

    public void failed(int id) {
        db.update("UPDATE dbo.AccessCodes SET failed_attempts = failed_attempts + 1 WHERE code_id = ?", id);
    }

    public void used(int id, LocalDateTime now) {
        db.update("UPDATE dbo.AccessCodes SET failed_attempts = 0, used_at = ? WHERE code_id = ?", now, id);
    }

    public void paid(int booking, PaymentType type, BigDecimal amount, LocalDateTime now) {
        db.update("""
                INSERT dbo.Payments (booking_id, payment_type, amount, status, paid_at)
                VALUES (?, ?, ?, 'SUCCESS', ?)
                """, booking, type.name(), amount, now);
    }

    public void log(int booking, Integer user, String action, String detail, LocalDateTime now) {
        boolean opened = "TEMP_OPEN".equals(action) || "DOOR_OPEN".equals(action) || "PICKUP".equals(action);
        events.publishEvent(new Change(opened ? find(booking).orElseThrow().lockerId() : null));
        db.update("""
                INSERT dbo.AccessLogs (booking_id, actor_id, action, detail, created_at)
                VALUES (?, ?, ?, ?, ?)
                """, booking, user, action, detail, now);
    }

    public void extend(Booking booking, LocalDateTime end, BigDecimal fee, LocalDateTime now) {
        db.update("""
                INSERT dbo.BookingExtensions (booking_id, old_end_time, new_end_time, fee, created_at)
                VALUES (?, ?, ?, ?, ?)
                """, booking.id(), booking.end(), end, fee, now);
        db.update("UPDATE dbo.Bookings SET end_time = ?, total_amount = total_amount + ? WHERE booking_id = ?",
                end, fee, booking.id());
        db.update("UPDATE dbo.AccessCodes SET expires_at = ? WHERE booking_id = ? AND revoked_at IS NULL",
                end, booking.id());
    }

    public List<Payment> payments(int booking) {
        return db.query("""
                SELECT payment_type, amount, paid_at FROM dbo.Payments
                WHERE booking_id = ? ORDER BY payment_id DESC
                """, (rs, row) -> new Payment(PaymentType.valueOf(rs.getString(1)), rs.getBigDecimal(2),
                date(rs, "paid_at")), booking);
    }

    public List<Extension> extensions(int booking) {
        return db.query("""
                SELECT old_end_time, new_end_time, fee FROM dbo.BookingExtensions
                WHERE booking_id = ? ORDER BY extension_id DESC
                """, (rs, row) -> new Extension(date(rs, "old_end_time"), date(rs, "new_end_time"),
                rs.getBigDecimal("fee")), booking);
    }

    public List<AccessEvent> logs(int booking) {
        return db.query("""
                SELECT action, detail, created_at FROM dbo.AccessLogs WHERE booking_id = ? ORDER BY log_id DESC
                """, (rs, row) -> new AccessEvent(rs.getString(1), rs.getString(2), date(rs, "created_at")),
                booking);
    }

    public List<Integer> expiring(LocalDateTime now) {
        return db.queryForList("""
                SELECT booking_id FROM dbo.Bookings
                WHERE status IN ('OPENED','CONFIRMED') AND end_time <= ?
                ORDER BY booking_id
                """, Integer.class, now);
    }

    public void markOverdue(int booking) {
        db.update("UPDATE dbo.Bookings SET status = 'OVERDUE' WHERE booking_id = ?", booking);
    }

    public List<Payment> revenue(LocalDateTime from, LocalDateTime until) {
        return db.query("""
                SELECT payment_type, amount, paid_at FROM dbo.Payments
                WHERE status = 'SUCCESS' AND paid_at >= ? AND paid_at < ? ORDER BY paid_at
                """, (rs, row) -> new Payment(PaymentType.valueOf(rs.getString(1)), rs.getBigDecimal(2),
                date(rs, "paid_at")), from, until);
    }

    private boolean exists(String query, Object... params) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT CAST(CASE WHEN EXISTS (" + query
                + ") THEN 1 ELSE 0 END AS bit)", Boolean.class, params));
    }

    private static LocalDateTime date(ResultSet rs, String field) throws SQLException {
        return rs.getObject(field, LocalDateTime.class);
    }
}
