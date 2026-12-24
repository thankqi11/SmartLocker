package vn.smartlocker.service;

import java.time.LocalDateTime;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import vn.smartlocker.dao.BankPaymentDao;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.BookingStatus;
import vn.smartlocker.model.Models.LockerStatus;

@Component
public class ReassignmentJob {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final BookingDao bookings;
    private final LockerDao lockers;
    private final BankPaymentDao bank;
    private final AppTime time;

    public ReassignmentJob(JdbcTemplate db, TransactionTemplate tx, BookingDao bookings,
                           LockerDao lockers, BankPaymentDao bank, AppTime time) {
        this.db = db;
        this.tx = tx;
        this.bookings = bookings;
        this.lockers = lockers;
        this.bank = bank;
        this.time = time;
    }

    @Scheduled(fixedDelay = 15000, initialDelay = 3000)
    public void check() {
        var now = time.now();
        var ids = db.queryForList("""
                SELECT b.booking_id FROM dbo.Bookings b
                WHERE b.status='CONFIRMED' AND b.start_time <= ? AND b.end_time > ?
                AND (EXISTS (SELECT 1 FROM dbo.Bookings a WHERE a.locker_id=b.locker_id
                    AND a.status IN ('OPENED','OVERDUE') AND a.end_time <= ?)
                    OR EXISTS (SELECT 1 FROM dbo.AccessLogs e WHERE e.booking_id=b.booking_id
                        AND e.action='WAIT_LOCKER' AND NOT EXISTS (SELECT 1 FROM dbo.AccessLogs f
                        WHERE f.booking_id=b.booking_id AND f.action IN ('REASSIGNED','READY_AGAIN'))))
                ORDER BY b.start_time, b.booking_id
                """, Integer.class, now, now, now);
        for (int id : ids) {
            try {
                tx.executeWithoutResult(status -> resolve(id, time.now()));
            } catch (RuntimeException ex) {
                LoggerFactory.getLogger(getClass()).warn("Cannot reassign booking {}, will retry", id, ex);
            }
        }
    }

    private void resolve(int id, LocalDateTime now) {
        var before = bookings.find(id).orElseThrow();
        var original = lockers.lock(before.lockerId()).orElseThrow();
        var b = bookings.find(id).orElseThrow();
        if (b.lockerId() != original.id() || b.status() != BookingStatus.CONFIRMED
                || now.isBefore(b.start()) || !now.isBefore(b.end())) return;
        boolean waiting = bookings.hasEvent(id, "WAIT_LOCKER");
        var previous = bookings.inUse(original.id());
        if (previous.isEmpty()) {
            if (waiting && original.status() == LockerStatus.AVAILABLE && !bookings.hasEvent(id, "READY_AGAIN"))
                bookings.log(id, null, "READY_AGAIN", "Bạn có thể dùng ngăn " + b.locker() + " như đã đặt.", now);
            return;
        }
        if (previous.get().end().isAfter(now)) return;

        // Lock each candidate before checking the rental calendar and payment holds.
        var candidates = db.queryForList("""
                SELECT locker_id FROM dbo.Lockers WHERE cabinet_id=? AND area_id=? AND type_id=?
                AND locker_id<>? AND archived=0 AND status='AVAILABLE' ORDER BY cabinet_position, locker_id
                """, Integer.class, original.cabinetId(), original.areaId(), original.typeId(), original.id());
        for (int candidate : candidates) {
            var door = lockers.lock(candidate).orElseThrow();
            if (door.archived() || door.status() != LockerStatus.AVAILABLE || door.typeId() != original.typeId()
                    || !door.size().equals(b.size()) || !original.cabinetId().equals(door.cabinetId())
                    || door.areaId() != original.areaId() || bank.held(candidate)
                    || bookings.inUse(candidate).isPresent() || bookings.overlaps(candidate, id, now, b.end())) continue;
            int changed = db.update("""
                    UPDATE dbo.Bookings SET locker_id=?, locker_code=?
                    WHERE booking_id=? AND locker_id=? AND status='CONFIRMED'
                    """, candidate, door.code(), id, original.id());
            if (changed == 1) bookings.log(id, null, "REASSIGNED", "Ngăn " + b.locker()
                    + " chưa được trả. Bạn được chuyển sang ngăn " + door.code()
                    + " cùng cụm. Giữ nguyên mã mở tủ, thời gian và giá thuê.", now);
            return;
        }
        if (!waiting) bookings.log(id, null, "WAIT_LOCKER",
                "Ngăn " + b.locker() + " chưa được trả. Hệ thống đang tìm ngăn cùng cỡ. Bạn có thể báo sự cố để được hỗ trợ.", now);
    }
}
