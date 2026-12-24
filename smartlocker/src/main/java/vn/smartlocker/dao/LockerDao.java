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
import org.springframework.stereotype.Repository;
import vn.smartlocker.model.Models.Area;
import vn.smartlocker.model.Models.Cabinet;
import vn.smartlocker.model.Models.CabinetLayout;
import vn.smartlocker.model.Models.Locker;
import vn.smartlocker.model.Models.LockerStatus;
import vn.smartlocker.model.Models.LockerType;
import vn.smartlocker.model.Models.MapLocker;

@Repository
public class LockerDao {
    private static final String COLUMNS = """
            l.locker_id, l.locker_code, l.area_id, a.area_name, l.type_id, t.type_name,
            t.description, t.price_per_hour, t.overdue_per_hour, l.status, l.archived,
            l.cabinet_id, l.cabinet_position
            """;
    private static final String JOINS = """
             JOIN dbo.Areas a ON a.area_id = l.area_id
             JOIN dbo.LockerTypes t ON t.type_id = l.type_id
            """;
    private static final String CABINETS = """
            SELECT c.cabinet_id, c.area_id, a.area_name, c.cabinet_name, c.address, c.layout
            FROM dbo.Cabinets c JOIN dbo.Areas a ON a.area_id = c.area_id
            """;

    private final JdbcTemplate db;

    private final ApplicationEventPublisher events;

    public LockerDao(JdbcTemplate db, ApplicationEventPublisher events) {
        this.db = db;
        this.events = events;
    }

    public List<Area> areas() {
        return db.query("SELECT area_id, area_name, address FROM dbo.Areas ORDER BY area_name",
                (rs, row) -> new Area(rs.getInt(1), rs.getString(2), rs.getString(3)));
    }

    public List<LockerType> types() {
        return db.query("""
                SELECT type_id, type_name, description, price_per_hour, overdue_per_hour
                FROM dbo.LockerTypes ORDER BY CASE type_name WHEN 'S' THEN 1 WHEN 'M' THEN 2 ELSE 3 END
                """, (rs, row) -> new LockerType(rs.getInt(1), rs.getString(2),
                rs.getString(3), rs.getBigDecimal(4), rs.getBigDecimal(5)));
    }

    public List<Cabinet> cabinets() {
        return db.query(CABINETS + " ORDER BY a.area_name, c.cabinet_id", LockerDao::readCabinet);
    }

    public List<Cabinet> cabinets(int area) {
        return db.query(CABINETS + " WHERE c.area_id = ? ORDER BY c.cabinet_id", LockerDao::readCabinet, area);
    }

    public int insertCabinet(int area, String name, String address, CabinetLayout layout) {
        return db.queryForObject("""
                INSERT dbo.Cabinets (area_id, cabinet_name, address, layout)
                OUTPUT inserted.cabinet_id VALUES (?, ?, ?, ?)
                """, Integer.class, area, name, address, layout.name());
    }

    public List<MapLocker> map(int area, LocalDateTime start, LocalDateTime end, boolean immediate) {
        return db.query("""
                SELECT %s,
                    CASE
                        WHEN l.status = 'MAINTENANCE' THEN 'MAINTENANCE'
                        WHEN l.status = 'OCCUPIED' AND ? = 1 THEN 'OCCUPIED'
                        WHEN EXISTS (
                            SELECT 1 FROM dbo.BankPayments p WHERE p.locker_id = l.locker_id AND p.active = 1
                        ) THEN 'RESERVED'
                        WHEN EXISTS (
                            SELECT 1 FROM dbo.Bookings b WHERE b.locker_id = l.locker_id
                            AND b.status IN ('CONFIRMED','OPENED','OVERDUE')
                            AND b.start_time < ? AND b.end_time > ?
                        ) THEN 'RESERVED'
                        ELSE 'AVAILABLE'
                    END AS selection_status
                FROM dbo.Lockers l %s
                WHERE l.area_id = ? AND l.archived = 0
                ORDER BY l.locker_code
                """.formatted(COLUMNS, JOINS),
                (rs, row) -> new MapLocker(read(rs), LockerStatus.valueOf(rs.getString("selection_status"))),
                immediate, end, start, area);
    }

    public List<Locker> all() {
        return db.query("SELECT " + COLUMNS + " FROM dbo.Lockers l " + JOINS
                + " WHERE l.archived = 0 ORDER BY a.area_name, l.locker_code", (rs, row) -> read(rs));
    }

    public List<Locker> inventory(int area) {
        return db.query("SELECT " + COLUMNS + " FROM dbo.Lockers l " + JOINS
                + " WHERE l.area_id = ? ORDER BY l.locker_code", (rs, row) -> read(rs), area);
    }

    public Optional<Locker> find(int id) {
        return db.query("SELECT " + COLUMNS + " FROM dbo.Lockers l " + JOINS + " WHERE l.locker_id = ?",
                (rs, row) -> read(rs), id).stream().findFirst();
    }

    public String address(int id) {
        return db.queryForObject("""
                SELECT COALESCE(c.address, a.address) FROM dbo.Lockers l
                JOIN dbo.Areas a ON a.area_id = l.area_id
                LEFT JOIN dbo.Cabinets c ON c.cabinet_id = l.cabinet_id
                WHERE l.locker_id = ?
                """, String.class, id);
    }

    public Optional<Locker> lock(int id) {
        // All writers for a locker acquire this row before reading or writing bookings.
        return db.query("SELECT " + COLUMNS + " FROM dbo.Lockers l WITH (UPDLOCK, ROWLOCK) "
                + JOINS + " WHERE l.locker_id = ?", (rs, row) -> read(rs), id).stream().findFirst();
    }

    public int insert(int area, int type, String code, String status, Integer cabinet, Integer position) {
        events.publishEvent(new Change());
        return db.queryForObject("""
                INSERT dbo.Lockers (area_id, type_id, locker_code, status, cabinet_id, cabinet_position)
                OUTPUT inserted.locker_id VALUES (?, ?, ?, ?, ?, ?)
                """, Integer.class, area, type, code, status, cabinet, position);
    }

    public void update(int id, int area, int type, String code, String status, Integer cabinet, Integer position) {
        events.publishEvent(new Change());
        db.update("""
                UPDATE dbo.Lockers SET area_id = ?, type_id = ?, locker_code = ?, status = ?,
                    cabinet_id = ?, cabinet_position = ?
                WHERE locker_id = ?
                """, area, type, code, status, cabinet, position, id);
    }

    public void assignCabinetPosition(int id, int cabinet, int position) {
        db.update("UPDATE dbo.Lockers SET cabinet_id = ?, cabinet_position = ? WHERE locker_id = ?",
                cabinet, position, id);
    }

    public void setStatus(int id, LockerStatus status) {
        db.update("UPDATE dbo.Lockers SET status = ? WHERE locker_id = ?", status.name(), id);
    }

    public void archive(int id) {
        events.publishEvent(new Change());
        db.update("UPDATE dbo.Lockers SET archived = 1 WHERE locker_id = ?", id);
    }

    public int updateRate(int id, BigDecimal previous, BigDecimal price) {
        int updated = db.update("""
                UPDATE dbo.LockerTypes SET price_per_hour = ?
                WHERE type_id = ? AND price_per_hour = ?
                """, price, id, previous);
        if (updated == 1) events.publishEvent(new Change());
        return updated;
    }

    public void newArea(String name, String address) {
        db.update("INSERT dbo.Areas (area_name, address) VALUES (?, ?)", name, address);
    }

    private static Locker read(ResultSet rs) throws SQLException {
        return new Locker(rs.getInt("locker_id"), rs.getString("locker_code"), rs.getInt("area_id"),
                rs.getString("area_name"), rs.getInt("type_id"), rs.getString("type_name"),
                rs.getString("description"), rs.getBigDecimal("price_per_hour"), rs.getBigDecimal("overdue_per_hour"),
                LockerStatus.valueOf(rs.getString("status")), rs.getBoolean("archived"),
                rs.getObject("cabinet_id", Integer.class), rs.getObject("cabinet_position", Integer.class));
    }

    private static Cabinet readCabinet(ResultSet rs, int row) throws SQLException {
        return new Cabinet(rs.getInt("cabinet_id"), rs.getInt("area_id"), rs.getString("area_name"),
                rs.getString("cabinet_name"), rs.getString("address"), CabinetLayout.valueOf(rs.getString("layout")));
    }
}
