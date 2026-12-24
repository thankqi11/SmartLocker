package vn.smartlocker.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.smartlocker.config.LockerSocket.Change;
import vn.smartlocker.config.SecurityConfig.Viewer;

@Service
public class SupportService {
    public static final List<String> CATEGORIES = List.of("Không mở được tủ", "Chưa có ngăn trống",
            "Cửa tủ bị kẹt", "Thanh toán", "Gia hạn hoặc trả tủ", "Đồ bỏ quên", "Vấn đề khác");
    public static final Map<String, String> STATES = Map.of("OPEN", "Chờ tiếp nhận", "PROCESSING", "Đang xử lý",
            "ANSWERED", "Đã phản hồi", "CLOSED", "Đã đóng");

    public record Ticket(int id, String customer, Integer booking, String locker,
                         String category, String state, LocalDateTime updated) {}
    public record Message(boolean staff, String body, LocalDateTime at) {}

    private static final String SELECT = """
            SELECT t.ticket_id, u.full_name, t.booking_id, b.locker_code, t.category, t.status, t.updated_at
            FROM dbo.SupportTickets t JOIN dbo.Users u ON u.user_id=t.user_id
            LEFT JOIN dbo.Bookings b ON b.booking_id=t.booking_id
            WHERE (t.user_id=? OR ?=1)
            """;
    private static final RowMapper<Ticket> ROW = (rs, i) -> new Ticket(rs.getInt(1), rs.getString(2),
            rs.getObject(3, Integer.class), rs.getString(4), rs.getString(5), rs.getString(6),
            rs.getTimestamp(7).toLocalDateTime());

    private final JdbcTemplate db;
    private final BookingService bookings;
    private final AppTime time;
    private final ApplicationEventPublisher events;

    public SupportService(JdbcTemplate db, BookingService bookings, AppTime time, ApplicationEventPublisher events) {
        this.db = db;
        this.bookings = bookings;
        this.time = time;
        this.events = events;
    }

    public List<Ticket> list(Viewer viewer, String state) {
        return db.query(SELECT + " AND (?='' OR t.status=?) ORDER BY t.updated_at DESC, t.ticket_id DESC",
                ROW, viewer.id(), viewer.admin(), state, state);
    }

    public Ticket ticket(Viewer viewer, int id) {
        return db.query(SELECT + " AND t.ticket_id=?", ROW, viewer.id(), viewer.admin(), id).stream()
                .findFirst().orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu hỗ trợ."));
    }

    public List<Message> conversation(Viewer viewer, int id) {
        return db.query("""
                SELECT m.author_id, t.user_id, m.body, m.created_at FROM dbo.SupportMessages m
                JOIN dbo.SupportTickets t ON m.ticket_id=t.ticket_id
                WHERE t.ticket_id=? AND (t.user_id=? OR ?=1) ORDER BY m.message_id
                """, (rs,i) -> new Message(rs.getInt(1) != rs.getInt(2), rs.getString(3),
                rs.getTimestamp(4).toLocalDateTime()), id, viewer.id(), viewer.admin());
    }

    @Transactional
    public int create(Viewer viewer, Integer booking, String category, String body) {
        if (viewer.admin() || !CATEGORIES.contains(category)) throw new BusinessException("Loại sự cố không hợp lệ.");
        if (booking != null) bookings.owned(booking, viewer.id());
        int id = db.queryForObject("""
                INSERT dbo.SupportTickets(user_id,booking_id,category,status,updated_at)
                OUTPUT inserted.ticket_id VALUES(?,?,?,'OPEN',?)
                """, Integer.class, viewer.id(), booking, category, time.now());
        message(viewer, id, body);
        return id;
    }

    @Transactional
    public void respond(Viewer viewer, int id, String action, String body) {
        String state = switch (action) {
            case "reply" -> viewer.admin() ? "ANSWERED" : "OPEN";
            case "close" -> "CLOSED";
            case "take" -> viewer.admin() ? "PROCESSING" : null;
            default -> null;
        };
        if (state == null || db.update("""
                UPDATE dbo.SupportTickets SET status=?,updated_at=?
                WHERE ticket_id=? AND (user_id=? OR ?=1) AND status<>'CLOSED'
                """, state, time.now(), id, viewer.id(), viewer.admin()) != 1)
            throw new BusinessException("Yêu cầu đã đóng hoặc không thể cập nhật.");
        if ("reply".equals(action)) message(viewer, id, body);
        else message(viewer, id, "take".equals(action) ? "Đã tiếp nhận sự cố." : "Đã đóng yêu cầu.");
    }

    private void message(Viewer viewer, int id, String body) {
        if (body.isBlank() || body.length() > 2000) throw new BusinessException("Nhập nội dung từ 1 đến 2.000 ký tự.");
        db.update("INSERT dbo.SupportMessages(ticket_id,author_id,body,created_at) VALUES(?,?,?,?)",
                id, viewer.id(), body.strip(), time.now());
        events.publishEvent(new Change());
    }
}
