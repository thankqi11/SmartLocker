package vn.smartlocker.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class Models {
	private Models() {
	}

	public enum LockerStatus {
		AVAILABLE("Còn trống"), OCCUPIED("Đang sử dụng"), MAINTENANCE("Bảo trì"), RESERVED("Đã có lịch");

		private final String label;

		LockerStatus(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}

		public String style() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public enum BookingStatus {
		CONFIRMED("Đã đặt"), OPENED("Đang thuê"), OVERDUE("Quá hạn"), COMPLETED("Hoàn tất"), CANCELLED("Đã hủy"),
		FORCED("Đã thu hồi");

		private final String label;

		BookingStatus(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}

		public String style() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		public boolean ongoing() {
			return this == CONFIRMED || inUse();
		}

		public boolean inUse() {
			return this == OPENED || this == OVERDUE;
		}
	}

	public enum PaymentType {
		RENTAL("Tiền thuê"), EXTENSION("Gia hạn"), OVERDUE("Phí quá hạn"), REFUND("Hoàn tiền");

		private final String label;

		PaymentType(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}
	}

	public record Account(int id, String email, String name, String role, String passwordHash) {
	}

	public record Area(int id, String name, String address) {
	}

	public enum CabinetLayout {
		MIXED("4S · 4M · 2L", List.of("M", "S", "S", "S", "S")),
		UNIFORM("6S · 3M · 2L", List.of("S", "S", "S", "S", "S", "S"));

		private final String label;
		private final List<List<String>> rows;
		private final List<String> positions;

		CabinetLayout(String label, List<String> topRow) {
			this.label = label;
			this.rows = List.of(topRow, List.of("M", "M", "M"), List.of("L", "L"));
			this.positions = rows.stream().flatMap(List::stream).toList();
		}

		public String label() { return label; }
		public List<List<String>> rows() { return rows; }
		public List<String> positions() { return positions; }
	}

	public record Cabinet(int id, int areaId, String area, String name, String address, CabinetLayout layout) {
	}

	public record LockerType(int id, String name, String description, BigDecimal rate, BigDecimal overdue) {
	}

	public record Locker(int id, String code, int areaId, String area, int typeId, String size, String description,
			BigDecimal rate, BigDecimal overdue, LockerStatus status, boolean archived, Integer cabinetId,
			Integer cabinetPosition) {
	}

	public record MapLocker(Locker locker, LockerStatus state) {
	}

	public record BookingWindow(LocalDateTime start, LocalDateTime end) {
	}

	public record Booking(int id, int userId, String customer, String email, int lockerId, String locker, String area,
			String size, LocalDateTime start, LocalDateTime end, LocalDateTime closed, BigDecimal total,
			BigDecimal rate, BigDecimal overdueRate, BookingStatus status) {
	}

	public record AccessCode(int id, String pinHash, String qrHash, LocalDateTime expires, int attempts) {
	}

	public record Payment(PaymentType type, BigDecimal amount, LocalDateTime at) {
	}

	public record AccessEvent(String action, String detail, LocalDateTime at) {
	}

	public record Extension(LocalDateTime previousEnd, LocalDateTime newEnd, BigDecimal fee) {
	}

	public record Revenue(String label, BigDecimal rent, BigDecimal extension, BigDecimal overdue, BigDecimal refunds,
			BigDecimal total, int bookings) {
	}
}
