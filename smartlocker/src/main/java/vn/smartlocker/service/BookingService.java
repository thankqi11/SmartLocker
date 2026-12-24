package vn.smartlocker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.smartlocker.dao.BankPaymentDao;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.model.BankPayment;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.*;

@Service
public class BookingService {
    public static final int MAX_HOURS = 12;
    public static final int MIN_MINUTES = 10;
    public static final int MAX_MINUTES = MAX_HOURS * 60;
    public static final int OVERDUE_GRACE_MINUTES = 15;
    private static final int BANK_CHECKOUT_MINUTES = 10;
    private static final int BANK_MIN_CHECKOUT_MINUTES = 1;
    private static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private record OneTime(String hash, LocalDateTime until) {}
    private final java.util.concurrent.ConcurrentMap<Integer,OneTime> otps = new java.util.concurrent.ConcurrentHashMap<>();

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60000)
    public void clearExpiredOtps() {
        var now = time.now();
        otps.values().removeIf(item -> !now.isBefore(item.until()));
    }

    @Transactional
    public String oneTimePin(int id, int user) {
        var booking = lockOwned(id, user);
        var now = time.now();
        if (!booking.status().ongoing() || (booking.status() == BookingStatus.CONFIRMED
                && (now.isBefore(booking.start().minusMinutes(15)) || !now.isBefore(booking.end()))))
            throw new BusinessException("Chưa đến giờ mở tủ hoặc đơn đã kết thúc.");
        var code = bookings.code(id).orElseThrow(BookingService::unknownBooking);
        if (code.attempts() >= MAX_ATTEMPTS) throw new BusinessException("Mã đã bị khóa. Hãy liên hệ quản trị viên.");
        String pin;
        do {
            pin = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        } while (encoder.matches(pin, code.pinHash()));
        otps.put(code.id(), new OneTime(encoder.encode(pin), now.plusMinutes(3)));
        return pin;
    }

    private boolean matchesPin(AccessCode code, String pin, LocalDateTime now) {
        OneTime otp = otps.get(code.id());
        if (otp != null && now.isBefore(otp.until()) && encoder.matches(pin, otp.hash()))
            return otps.remove(code.id(), otp);
        return encoder.matches(pin, code.pinHash());
    }

    private final LockerDao lockers;
    private final BookingDao bookings;
    private final BankPaymentDao bank;
    private final AppTime time;
    private final PasswordEncoder encoder;

    public BookingService(LockerDao lockers, BookingDao bookings, BankPaymentDao bank, AppTime time, PasswordEncoder encoder) {
        this.lockers = lockers;
        this.bookings = bookings;
        this.bank = bank;
        this.time = time;
        this.encoder = encoder;
    }

    public record Slot(LocalDateTime start, LocalDateTime end, int minutes, boolean immediate) {}
    public record Quote(Locker locker, Slot slot, BigDecimal amount) {}
    public record Credentials(String pin, String token) {}
    public record Receipt(int id, Credentials credentials) {}

    public static int requestedMinutes(Integer minutes, Integer legacyHours) {
        if (minutes != null) {
            return minutes;
        }
        if (legacyHours == null) {
            return 60;
        }
        validHours(legacyHours);
        return legacyHours * 60;
    }

    public Slot slot(String mode, LocalDateTime localStart, int minutes) {
        return slot(mode, localStart, minutes, time.now());
    }

    private Slot slot(String mode, LocalDateTime localStart, int minutes, LocalDateTime now) {
        validMinutes(minutes);
        if ("now".equals(mode)) {
            return new Slot(now, now.plusMinutes(minutes), minutes, true);
        }
        if (!"scheduled".equals(mode) || localStart == null || localStart.getSecond() != 0 || localStart.getNano() != 0) {
            throw new BusinessException("Hãy chọn ngày, giờ và phút bắt đầu cho đơn đặt trước.");
        }
        LocalDateTime start = time.utc(localStart);
        if (start.isBefore(now)) {
            throw new BusinessException("Giờ bắt đầu đã qua. Hãy chọn khung giờ khác.");
        }
        return new Slot(start, start.plusMinutes(minutes), minutes, false);
    }

    public Slot availabilitySlot(Slot slot, boolean bankCheckout) {
        if (!bankCheckout || !slot.immediate()) {
            return slot;
        }
        return new Slot(slot.start(), slot.end().plusMinutes(BANK_CHECKOUT_MINUTES), slot.minutes(), true);
    }

    public Quote quote(int lockerId, Slot slot, boolean bankCheckout) {
        Locker locker = lockers.find(lockerId).orElseThrow(BookingService::unavailable);
        checkAvailability(locker, availabilitySlot(slot, bankCheckout));
        return new Quote(locker, slot, rentalCharge(locker.rate(), slot.minutes()));
    }

    public List<BookingWindow> availableWindows(Locker locker, LocalDate day, boolean bankCheckout) {
        if (blockedForBooking(locker)) {
            return List.of();
        }
        LocalDateTime dayStart = time.utc(day.atStartOfDay());
        LocalDateTime dayEnd = time.utc(day.plusDays(1).atStartOfDay());
        LocalDateTime earliest = roundUpToMinute(time.now().plusMinutes(bankCheckout ? BANK_MIN_CHECKOUT_MINUTES : 0));
        LocalDateTime cursor = earliest.isAfter(dayStart) ? earliest : dayStart;
        if (!cursor.isBefore(dayEnd)) {
            return List.of();
        }
        // Include room for the longest rental that begins on the selected day.
        LocalDateTime horizon = dayEnd.plusMinutes(MAX_MINUTES - 1);
        List<BookingWindow> windows = new ArrayList<>();
        for (BookingWindow busy : bookings.overlappingPeriods(locker.id(), cursor, horizon)) {
            LocalDateTime freeEnd = busy.start().truncatedTo(ChronoUnit.MINUTES);
            if (!cursor.plusMinutes(MIN_MINUTES).isAfter(freeEnd)) {
                windows.add(new BookingWindow(cursor, freeEnd));
            }
            LocalDateTime busyEnd = roundUpToMinute(busy.end());
            if (busyEnd.isAfter(cursor)) {
                cursor = busyEnd;
            }
            if (!cursor.isBefore(dayEnd)) {
                return windows;
            }
        }
        windows.add(new BookingWindow(cursor, horizon));
        return windows;
    }

    private static LocalDateTime roundUpToMinute(LocalDateTime value) {
        LocalDateTime minute = value.truncatedTo(ChronoUnit.MINUTES);
        return minute.equals(value) ? minute : minute.plusMinutes(1);
    }

    @Transactional
    public Receipt book(int user, int lockerId, String mode, LocalDateTime start, int minutes,
                        BigDecimal quotedAmount, UUID requestId) {
        Locker locker = lockers.lock(lockerId).orElseThrow(BookingService::unavailable);
        var existing = bookings.byCheckoutToken(requestId.toString(), user, lockerId);
        if (existing.isPresent()) {
            return new Receipt(existing.get().id(), null);
        }
        LocalDateTime now = time.now();
        Slot slot = slot(mode, start, minutes, now);
        checkAvailability(locker, slot);
        BigDecimal amount = rentalCharge(locker.rate(), minutes);
        if (amount.compareTo(quotedAmount) != 0) {
            throw new BusinessException("Đơn giá đã thay đổi. Vui lòng kiểm tra số tiền mới trước khi thanh toán.");
        }

        return issueBooking(user, locker, requestId.toString(), slot, now, amount, locker.rate(), locker.overdue());
    }

    @Transactional
    public BankPayment holdBankPayment(int user, int lockerId, String mode, LocalDateTime start, int minutes,
                                       BigDecimal quotedAmount, UUID requestId) {
        Locker locker = lockers.lock(lockerId).orElseThrow(BookingService::unavailable);
        var prior = bank.byRequest(user, lockerId, requestId.toString());
        if (prior.isPresent()) {
            return prior.get();
        }
        if (bookings.byCheckoutToken(requestId.toString(), user, lockerId).isPresent()) {
            throw new BusinessException("Yêu cầu này đã có đơn thuê.");
        }
        LocalDateTime now = time.now();
        Slot slot = slot(mode, start, minutes, now);
        BigDecimal amount = rentalCharge(locker.rate(), minutes);
        if (amount.compareTo(quotedAmount) != 0) {
            throw new BusinessException("Đơn giá đã thay đổi. Vui lòng kiểm tra số tiền mới.");
        }
        long wholeAmount = dong(amount);
        LocalDateTime expires = now.plusMinutes(BANK_CHECKOUT_MINUTES).truncatedTo(ChronoUnit.SECONDS);
        if (!slot.immediate() && slot.start().isBefore(expires)) {
            expires = slot.start();
        }
        if (expires.isBefore(now.plusMinutes(BANK_MIN_CHECKOUT_MINUTES))) {
            throw new BusinessException("Hãy chọn khung giờ còn ít nhất một phút để thanh toán.");
        }
        BankPayment payment = new BankPayment(RANDOM.nextLong(1_000_000L, 9_000_000_000_000_000L),
                user, locker.id(), requestId.toString(), slot.start(), expires, minutes, slot.immediate(),
                wholeAmount, locker.rate(), locker.overdue(), null, null, null, null, "PENDING",
                PaymentType.RENTAL, null);
        checkAvailability(locker, new Slot(slot.start(), payment.end(), minutes, slot.immediate()));
        bank.insert(payment);
        return payment;
    }

    @Transactional
    public Receipt finishBankPayment(BankPayment payment, PayOsClient.Result result, boolean claim) {
        Locker locker = lockers.lock(payment.locker()).orElseThrow(BookingService::unavailable);
        BankPayment latest = bank.find(payment.code()).orElseThrow(BookingService::unknownBooking);
        if (!latest.pending()) {
            return latest.booking() == null ? null : new Receipt(latest.booking(), null);
        }
        if (!result.settled(latest.amount())) {
            if (result.terminal()) {
                bank.finish(latest.code(), result.paid() == 0 && !result.status().equals("PAID")
                        ? "CLOSED" : "REVIEW", result.paid(), null);
            }
            return null;
        }
        LocalDateTime now = time.now();
        if (!latest.rental()) {
            return settleCharge(latest, now);
        }
        if (!now.isBefore(latest.end())) {
            bank.finish(latest.code(), "REVIEW", result.paid(), null);
            return null;
        }
        if (!claim) {
            return null;
        }
        LocalDateTime start = latest.immediate()
                ? (now.isAfter(latest.expires()) ? latest.expires() : now)
                : latest.start();
        Slot slot = new Slot(start, start.plusMinutes(latest.minutes()), latest.minutes(), latest.immediate());
        if (locker.archived() || locker.status() == LockerStatus.MAINTENANCE
                || (slot.immediate() && locker.status() == LockerStatus.OCCUPIED)
                || bookings.overlaps(locker.id(), 0, slot.start(), slot.end())) {
            bank.finish(latest.code(), "REVIEW", result.paid(), null);
            return null;
        }
        Receipt receipt = issueBooking(latest.user(), locker, latest.requestId(), slot, now,
                BigDecimal.valueOf(latest.amount()), latest.rate(), latest.overdueRate());
        bank.finish(latest.code(), "BOOKED", result.paid(), receipt.id());
        return receipt;
    }

    private Receipt issueBooking(int user, Locker locker, String token, Slot slot, LocalDateTime now,
                                 BigDecimal amount, BigDecimal rate, BigDecimal overdueRate) {
        BookingStatus status = slot.immediate() ? BookingStatus.OPENED : BookingStatus.CONFIRMED;
        int id = bookings.insert(user, locker, token, slot.start(), slot.end(), now, amount, rate, overdueRate, status);
        bookings.paid(id, PaymentType.RENTAL, amount, now);
        if (slot.immediate()) {
            lockers.setStatus(locker.id(), LockerStatus.OCCUPIED);
        }
        Credentials credentials = issueCode(id, slot.end());
        bookings.log(id, user, "BOOKED", "Đã xác nhận tiền thuê và cấp mã mở tủ.", now);
        return new Receipt(id, credentials);
    }

    public Booking owned(int booking, int user) {
        return bookings.find(booking).filter(row -> row.userId() == user)
                .orElseThrow(BookingService::unknownBooking);
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public void open(int id, int user, String secret, boolean qr) {
        Booking booking = lockOwned(id, user);
        if (bookings.hasEvent(id, "PICKUP")) throw new BusinessException("Đang lấy đồ. Hãy xác nhận đóng cửa tại tủ.");
        unlock(booking, user, secret, qr);
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public Locker openAtDoor(int cabinet, int lockerId, Integer qrBooking, String secret) {
        Locker door = lockedDoor(cabinet, lockerId);
        requireClosed(cabinet, lockerId);
        Booking booking = bookings.atDoor(lockerId, time.now()).orElseThrow(BookingService::unavailable);
        if (qrBooking != null && qrBooking != booking.id()) throw unavailable();
        unlock(booking, null, secret, qrBooking != null);
        return door;
    }

    private Locker lockedDoor(int cabinet, int lockerId) {
        Locker door = lockers.lock(lockerId).orElseThrow(BookingService::unavailable);
        if (door.archived() || door.status() == LockerStatus.MAINTENANCE
                || !Integer.valueOf(cabinet).equals(door.cabinetId()))
            throw new BusinessException("Hãy kiểm tra lại cụm tủ và ngăn đã chọn.");
        return door;
    }

    private void requireClosed(int cabinet, int locker) {
        if (bookings.openDoors(cabinet).containsKey(locker))
            throw new BusinessException("Cửa đang mở. Hãy đóng cửa trước khi tiếp tục.");
    }

    @Transactional
    public Locker closeDoor(int cabinet, int locker, long opening, boolean collected) {
        Locker door = lockedDoor(cabinet, locker);
        if (!Long.valueOf(opening).equals(bookings.openDoors(cabinet).get(locker)))
            throw new BusinessException("Trạng thái cửa đã thay đổi. Vui lòng kiểm tra lại.");
        Booking booking = bookings.inUse(locker).orElseThrow(BookingService::unavailable);
        boolean pickup = bookings.hasEvent(booking.id(), "PICKUP");
        if (pickup != collected) throw new BusinessException("Hãy kiểm tra đồ đạc trước khi xác nhận đóng cửa trả tủ.");
        bookings.log(booking.id(), null, "DOOR_CLOSE", "Đã đóng cửa tại bảng điều khiển.", time.now());
        if (pickup) complete(booking, booking.userId(), BookingStatus.COMPLETED, "CHECK_OUT",
                "Đã lấy đồ và đóng cửa trả tủ.", time.now());
        return door;
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public DoorReturn returnAtDoor(int cabinet, int locker, Integer qrBooking, String secret) {
        Locker door = lockedDoor(cabinet, locker);
        requireClosed(cabinet, locker);
        Booking booking = bookings.inUse(locker).orElseThrow(() -> new BusinessException("Ngăn này chưa có phiên thuê đang sử dụng."));
        if (qrBooking != null && qrBooking != booking.id()) throw new BusinessException("QR không thuộc phiên thuê hiện tại.");
        var now = time.now();
        var code = verify(booking, secret, qrBooking != null, false, now);
        bookings.used(code.id(), now);
        if (bookings.hasEvent(booking.id(), "PICKUP_PAID")) return pickup(door, booking);
        BankPayment pending = existingCharge(booking.id(), PaymentType.OVERDUE);
        if (pending != null || overdueFee(booking, now).signum() > 0)
            bookings.log(booking.id(), null, "PICKUP_FEE", "Chờ trả phí trước khi lấy đồ tại tủ.", now);
        if (pending != null) return new DoorReturn(door, pending);
        BigDecimal fee = overdueFee(booking, now);
        if (fee.signum() > 0) {
            int minutes = Math.toIntExact(Duration.between(booking.start(), booking.end()).toMinutes());
            return new DoorReturn(door, holdCharge(booking, PaymentType.OVERDUE, minutes, fee, now));
        }
        return pickup(door, booking);
    }

    // A background payment check must never open an unattended door.
    @Transactional
    public Locker collect(int cabinet, long payment, String token) {
        var charge = bank.find(payment).filter(p -> p.purpose() == PaymentType.OVERDUE
                && "BOOKED".equals(p.state()) && p.requestId().equals(token)).orElseThrow(BookingService::unknownBooking);
        var door = lockedDoor(cabinet, charge.locker());
        var booking = bookings.inUse(door.id()).filter(b -> charge.targetBooking().equals(b.id()))
                .orElseThrow(BookingService::unknownBooking);
        if (!bookings.hasEvent(booking.id(), "PICKUP_PAID") || bookings.hasEvent(booking.id(), "PICKUP")
                || !time.now().isBefore(charge.expires()))
            throw new BusinessException("Vui lòng chọn Trả tủ và xác thực lại để lấy đồ.");
        return pickup(door, booking).door();
    }

    private DoorReturn pickup(Locker door, Booking booking) {
        bookings.log(booking.id(), null, "PICKUP", "Đã mở cửa để lấy đồ, chờ xác nhận đóng cửa.", time.now());
        return new DoorReturn(door, null);
    }

    public record DoorReturn(Locker door, BankPayment payment) {}

    private void unlock(Booking booking, Integer user, String secret, boolean qr) {
        int id = booking.id();
        LocalDateTime now = time.now();
        if ((booking.status() != BookingStatus.OPENED && booking.status() != BookingStatus.CONFIRMED)
                || now.isBefore(booking.start().minusMinutes(15)) || !now.isBefore(booking.end())) {
            throw new BusinessException("Chỉ có thể mở tủ từ 15 phút trước giờ bắt đầu đến khi hết giờ thuê.");
        }
        if (booking.status() == BookingStatus.CONFIRMED
                && bookings.occupiedOrClaimable(booking.lockerId(), id, now)) {
            throw new BusinessException("Tủ vẫn thuộc phiên thuê trước. Đến giờ nhận tủ, hệ thống sẽ tìm ngăn cùng cỡ. Hãy xem chi tiết đơn hoặc chọn Báo sự cố.");
        }
        AccessCode code = verify(booking, secret, qr, true, now);
        bookings.opened(id, now);
        lockers.setStatus(booking.lockerId(), LockerStatus.OCCUPIED);
        bookings.used(code.id(), now);
        bookings.log(id, user, user == null ? "DOOR_OPEN" : "TEMP_OPEN", (user == null ? "Đã mở tại bảng điều khiển bằng " : "Đã mô phỏng mở tủ bằng ")
                + (qr ? "QR." : "PIN."), now);
    }

    public int remainingExtensionHours(Booking booking) {
        Duration remaining = Duration.ofHours(MAX_HOURS).minus(Duration.between(booking.start(), booking.end()));
        return Math.max(0, Math.toIntExact(remaining.toHours()));
    }

    private static long dong(BigDecimal amount) {
        try {
            return amount.longValueExact();
        } catch (ArithmeticException e) {
            throw new BusinessException("Thanh toán VietQR yêu cầu số tiền nguyên theo đồng Việt Nam.");
        }
    }

    // Called after locking the locker. The original booking is never replaced by a charge.
    private BankPayment holdCharge(Booking booking, PaymentType purpose, int minutes,
                                   BigDecimal amount, LocalDateTime now) {
        LocalDateTime expires = now.plusMinutes(BANK_CHECKOUT_MINUTES).truncatedTo(ChronoUnit.SECONDS);
        if (purpose == PaymentType.EXTENSION && booking.end().isBefore(expires)) {
            expires = booking.end().truncatedTo(ChronoUnit.SECONDS);
        }
        if (expires.isBefore(now.plusMinutes(BANK_MIN_CHECKOUT_MINUTES))) {
            throw new BusinessException("Cần còn ít nhất một phút để thanh toán gia hạn qua VietQR.");
        }
        BankPayment charge = new BankPayment(RANDOM.nextLong(1_000_000L, 9_000_000_000_000_000L),
                booking.userId(), booking.lockerId(), UUID.randomUUID().toString(), booking.end(),
                expires, minutes, false, dong(amount), booking.rate(), booking.overdueRate(),
                null, null, null, null, "PENDING", purpose, booking.id());
        bank.insert(charge);
        return charge;
    }

    private Receipt settleCharge(BankPayment charge, LocalDateTime now) {
        Booking booking = bookings.find(charge.targetBooking()).orElseThrow(BookingService::unknownBooking);
        boolean applicable = booking.userId() == charge.user() && booking.lockerId() == charge.locker()
                && booking.end().equals(charge.start()) && booking.status().inUse();
        BigDecimal amount = BigDecimal.valueOf(charge.amount());
        if (charge.purpose() == PaymentType.EXTENSION) {
            int hours = charge.hours();
            applicable = applicable && hours > 0 && charge.minutes() == hours * 60
                    && extensionAllowed(booking, hours, now) && amount.compareTo(charge(booking.rate(), hours)) == 0;
            if (applicable) {
                applyExtension(booking, hours, amount, now);
            }
        } else {
            // Honour the fee quoted at PIN confirmation for the lifetime of this QR.
            applicable = applicable && charge.purpose() == PaymentType.OVERDUE && now.isAfter(booking.end())
                    && (now.isBefore(charge.expires()) || amount.compareTo(overdueFee(booking, now)) == 0);
            if (applicable) {
                bookings.paid(booking.id(), PaymentType.OVERDUE, amount, now);
                if (bookings.hasEvent(booking.id(), "PICKUP_FEE"))
                    bookings.log(booking.id(), null, "PICKUP_PAID", "Đã thu phí. Chọn Trả tủ tại màn hình tủ để lấy đồ.", now);
                else complete(booking, booking.userId(), BookingStatus.COMPLETED, "CHECK_OUT",
                        "Đã thanh toán phí quá hạn qua payOS và trả tủ.", now);
            }
        }
        bank.finish(charge.code(), applicable ? "BOOKED" : "REVIEW", charge.amount(), applicable ? booking.id() : null);
        return applicable ? new Receipt(booking.id(), null) : null;
    }

    private boolean extensionAllowed(Booking booking, int hours, LocalDateTime now) {
        return booking.status() == BookingStatus.OPENED && now.isBefore(booking.end())
                && hours <= remainingExtensionHours(booking)
                && !bookings.overlaps(booking.lockerId(), booking.id(), booking.end(), booking.end().plusHours(hours));
    }

    private BankPayment existingCharge(int id, PaymentType purpose) {
        BankPayment current = bank.openCharge(id).orElse(null);
        // A disputed extension does not change the due time or prevent a separate return.
        if (current != null && current.extensionUnderReview() && purpose == PaymentType.OVERDUE) {
            return null;
        }
        if (current != null && (!current.pending() || current.purpose() != purpose)) {
            throw new BusinessException("Hãy kiểm tra giao dịch đang chờ hoặc cần đối soát của đơn này.");
        }
        return current;
    }

    @Transactional
    public BankPayment extend(int id, int user, int hours, LocalDateTime quotedEnd) {
        validHours(hours);
        Booking booking = lockOwned(id, user);
        return extendLocked(booking, hours, quotedEnd, false);
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public ExtensionAccess previewExtension(int cabinet, int locker, Integer qrBooking, String secret) {
        requireClosed(cabinet, locker);
        Locker door = lockedDoor(cabinet, locker);
        Booking booking = bookings.inUse(locker).orElseThrow(() -> new BusinessException("Ngăn này chưa có phiên thuê đang sử dụng."));
        if (qrBooking != null && qrBooking != booking.id()) throw new BusinessException("QR không thuộc phiên thuê hiện tại.");
        var now = time.now();
        if (!now.isBefore(booking.end())) throw new BusinessException("Đơn đã hết giờ thuê. Hãy chọn Trả tủ.");
        var code = verify(booking, secret, qrBooking != null, true, now);
        bookings.used(code.id(), now);
        int limit = remainingExtensionHours(booking);
        var pending = existingCharge(booking.id(), PaymentType.EXTENSION);
        if (pending == null && bank.held(locker)) throw new BusinessException("Ngăn đang có giao dịch khác.");
        while (limit > 0 && bookings.overlaps(locker, booking.id(), booking.end(), booking.end().plusHours(limit))) limit--;
        if (limit == 0) throw new BusinessException("Không còn giờ trống để gia hạn. Tổng thời gian thuê tối đa 12 giờ.");
        return new ExtensionAccess(booking.id(), code.id(), cabinet, locker, booking.end(), booking.rate(), limit,
                pending == null ? 0 : pending.hours());
    }

    public record ExtensionAccess(int booking, int code, int cabinet, int locker, LocalDateTime end,
                                  BigDecimal rate, int limit, int pending) {}

    @Transactional
    public DoorReturn extendAtDoor(ExtensionAccess access, int hours) {
        validHours(hours);
        Locker door = lockedDoor(access.cabinet(), access.locker());
        requireClosed(access.cabinet(), door.id());
        Booking booking = bookings.inUse(door.id()).filter(b -> b.id() == access.booking()).orElseThrow(BookingService::unavailable);
        bookings.code(booking.id()).filter(c -> c.id() == access.code() && c.attempts() < MAX_ATTEMPTS)
                .orElseThrow(BookingService::unavailable);
        return new DoorReturn(door, extendLocked(booking, hours, access.end(), true));
    }

    private BankPayment extendLocked(Booking booking, int hours, LocalDateTime quotedEnd, boolean terminal) {
        int id = booking.id();
        if (bookings.hasEvent(id, "PICKUP")) throw new BusinessException("Đang trả tủ, không thể gia hạn.");
        BankPayment pending = existingCharge(id, PaymentType.EXTENSION);
        if (pending != null) {
            if (pending.minutes() != hours * 60 || !pending.start().equals(quotedEnd)) {
                throw new BusinessException("Đơn đã có yêu cầu gia hạn khác đang chờ thanh toán.");
            }
            return pending;
        }
        if (bank.held(booking.lockerId())) {
            throw new BusinessException("Tủ đang có giao dịch thanh toán. Vui lòng thử gia hạn sau.");
        }
        LocalDateTime now = time.now();
        if (booking.status() != BookingStatus.OPENED || !now.isBefore(booking.end())) {
            throw new BusinessException("Chỉ được gia hạn khi tủ đang thuê và còn thời gian.");
        }
        if (!booking.end().equals(quotedEnd)) {
            throw new BusinessException("Giờ kết thúc đã thay đổi. Vui lòng kiểm tra lại đơn.");
        }
        if (hours > remainingExtensionHours(booking)) {
            throw new BusinessException("Tổng thời lượng thuê sau gia hạn tối đa là 12 giờ.");
        }
        if (bookings.overlaps(booking.lockerId(), id, booking.end(), booking.end().plusHours(hours))) {
            throw new BusinessException("Đã có đơn đặt trong khung giờ gia hạn này.");
        }
        BigDecimal fee = charge(booking.rate(), hours);
        if (terminal || bank.bankBooking(id)) {
            return holdCharge(booking, PaymentType.EXTENSION, hours * 60, fee, now);
        }
        applyExtension(booking, hours, fee, now);
        return null;
    }

    private void applyExtension(Booking booking, int hours, BigDecimal fee, LocalDateTime now) {
        bookings.paid(booking.id(), PaymentType.EXTENSION, fee, now);
        bookings.extend(booking, booking.end().plusHours(hours), fee, now);
        bookings.log(booking.id(), booking.userId(), "EXTENSION", "Đã gia hạn thêm " + hours + " giờ.", now);
    }

    public boolean canCancel(Booking booking, LocalDateTime now) {
        return booking.status() == BookingStatus.CONFIRMED && !now.isAfter(booking.start().minusMinutes(30))
                && !bank.bankBooking(booking.id());
    }

    @Transactional
    public void cancel(int id, int user) {
        Booking booking = lockOwned(id, user);
        LocalDateTime now = time.now();
        if (bank.bankBooking(id)) {
            throw new BusinessException("Hãy liên hệ quản trị viên để xử lý hủy và hoàn tiền ngân hàng.");
        }
        if (!canCancel(booking, now)) {
            throw new BusinessException("Chỉ được hủy đơn chưa mở tủ và còn ít nhất 30 phút trước giờ bắt đầu.");
        }
        bookings.close(id, BookingStatus.CANCELLED, now);
        bookings.paid(id, PaymentType.REFUND, booking.total(), now);
        bookings.log(id, user, "CANCEL", "Đã hủy đơn và ghi nhận hoàn tiền mô phỏng.", now);
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public BankPayment checkout(int id, int user, String pin, BigDecimal approvedFee) {
        Booking booking = lockOwned(id, user);
        LocalDateTime now = time.now();
        if (booking.status() == BookingStatus.COMPLETED) {
            return null;
        }
        if (!booking.status().inUse()) {
            throw new BusinessException("Đơn này chưa mở tủ hoặc đã kết thúc.");
        }
        Locker door = lockers.lock(booking.lockerId()).orElseThrow(BookingService::unavailable);
        if (door.cabinetId() != null) requireClosed(door.cabinetId(), door.id());
        if (bookings.hasEvent(id, "PICKUP_PAID"))
            throw new BusinessException("Đã thu phí. Chọn Trả tủ tại màn hình tủ để lấy đồ.");
        BankPayment pending = existingCharge(id, PaymentType.OVERDUE);
        if (pending != null) {
            return pending;
        }
        AccessCode code = verify(booking, pin, false, false, now);
        bookings.used(code.id(), now);

        BigDecimal fee = overdueFee(booking, now);
        if (fee.signum() > 0) {
            if (approvedFee == null || fee.compareTo(approvedFee) != 0) {
                throw new BusinessException("Phí quá hạn đã thay đổi. Vui lòng kiểm tra lại trước khi trả tủ.");
            }
            if (bank.bankBooking(id)) {
                int minutes = Math.toIntExact(Duration.between(booking.start(), booking.end()).toMinutes());
                return holdCharge(booking, PaymentType.OVERDUE, minutes, fee, now);
            }
            bookings.paid(id, PaymentType.OVERDUE, fee, now);
        }
        complete(booking, user, BookingStatus.COMPLETED, "CHECK_OUT", "Đã mô phỏng mở khóa và trả tủ.", now);
        return null;
    }

    public BigDecimal overdueFee(Booking booking, LocalDateTime now) {
        if (!now.isAfter(booking.end().plusMinutes(OVERDUE_GRACE_MINUTES))
                || bookings.hasEvent(booking.id(), "PICKUP_PAID") || bookings.hasEvent(booking.id(), "PICKUP")) {
            return BigDecimal.ZERO;
        }
        long millis = Duration.between(booking.end(), now).toMillis();
        long hours = (millis + 3_599_999) / 3_600_000;
        return charge(booking.overdueRate(), hours);
    }

    @Transactional
    public Credentials reset(int id, int admin) {
        Booking booking = lockBooking(id);
        LocalDateTime now = time.now();
        if (!booking.status().ongoing()
                || (booking.status() == BookingStatus.CONFIRMED && !now.isBefore(booking.end()))) {
            throw new BusinessException("Đơn thuê đã kết thúc, không thể cấp lại mã.");
        }
        bookings.revoke(id, now);
        Credentials credentials = issueCode(id, booking.end());
        bookings.log(id, admin, "RESET_PIN", "Quản trị viên đã cấp mã mới. Mã cũ đã hết hiệu lực.", now);
        return credentials;
    }

    public boolean canForce(Booking booking, LocalDateTime now) {
        return booking.status().inUse() && now.isAfter(booking.end().plusHours(24));
    }

    @Transactional
    public void force(int id, int admin, String reason) {
        Booking booking = lockBooking(id);
        LocalDateTime now = time.now();
        if (!canForce(booking, now)) {
            throw new BusinessException("Chỉ được thu hồi tủ khi đơn đã quá hạn trên 24 giờ.");
        }
        reason = reason.strip();
        if (reason.isEmpty() || reason.length() > 500) {
            throw new BusinessException("Hãy nhập lý do thu hồi từ 1 đến 500 ký tự.");
        }
        complete(booking, admin, BookingStatus.FORCED, "FORCE_CHECKOUT", reason, now);
    }

    @Transactional
    public void expire(int id) {
        Booking booking = lockBooking(id);
        LocalDateTime now = time.now();
        if (booking.end().isAfter(now)) {
            return;
        }
        if (booking.status() == BookingStatus.OPENED) {
            bookings.markOverdue(id);
            bookings.log(id, null, "OVERDUE", "Phiên thuê đã qua giờ kết thúc.", now);
        } else if (booking.status() == BookingStatus.CONFIRMED) {
            bookings.close(id, BookingStatus.COMPLETED, now);
            bookings.log(id, null, "NO_SHOW", "Khung giờ đã hết và khách chưa mở tủ.", now);
        }
    }

    private void checkAvailability(Locker locker, Slot slot) {
        if (blockedForBooking(locker)
                || (slot.immediate() && locker.status() == LockerStatus.OCCUPIED)
                || bookings.overlaps(locker.id(), 0, slot.start(), slot.end())) {
            throw unavailable();
        }
    }

    private boolean blockedForBooking(Locker locker) {
        return locker.archived() || locker.status() == LockerStatus.MAINTENANCE || bank.held(locker.id());
    }

    private Booking lockOwned(int id, int user) {
        Booking found = owned(id, user);
        lockers.lock(found.lockerId()).orElseThrow(BookingService::unavailable);
        return lockedSnapshot(found);
    }

    private Booking lockBooking(int id) {
        Booking found = bookings.find(id).orElseThrow(BookingService::unknownBooking);
        lockers.lock(found.lockerId()).orElseThrow(BookingService::unavailable);
        return lockedSnapshot(found);
    }

    private Booking lockedSnapshot(Booking found) {
        Booking current = bookings.find(found.id()).orElseThrow(BookingService::unknownBooking);
        if (current.lockerId() != found.lockerId())
            throw new BusinessException("Ngăn của bạn vừa thay đổi. Hãy xem lại chi tiết đơn thuê.");
        return current;
    }

    private AccessCode verify(Booking booking, String secret, boolean qr, boolean checkExpiry, LocalDateTime now) {
        AccessCode code = bookings.code(booking.id()).orElseThrow(() -> new BusinessException("Mã mở tủ đã bị thu hồi."));
        if (checkExpiry && !now.isBefore(code.expires())) {
            throw new BusinessException("Mã mở tủ đã hết hạn sử dụng.");
        }
        if (code.attempts() >= MAX_ATTEMPTS) {
            throw new BusinessException("Mã đã bị khóa sau 5 lần nhập sai. Hãy liên hệ quản trị viên để được cấp mã mới.");
        }
        boolean matches = qr
                ? secret.length() == 36 && MessageDigest.isEqual(digest(secret).getBytes(StandardCharsets.US_ASCII),
                        code.qrHash().getBytes(StandardCharsets.US_ASCII))
                : secret.matches("[0-9]{6}") && matchesPin(code, secret, now);
        if (!matches) {
            bookings.failed(code.id());
            int tries = MAX_ATTEMPTS - code.attempts() - 1;
            throw new BusinessException.InvalidCode(tries == 0
                    ? "Mã đã bị khóa. Hãy liên hệ quản trị viên."
                    : "Mã không đúng. Bạn còn " + tries + " lần thử.");
        }
        return code;
    }

    private Credentials issueCode(int id, LocalDateTime expires) {
        String pin = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        String token = UUID.randomUUID().toString();
        bookings.addCode(id, encoder.encode(pin), digest(token), expires);
        return new Credentials(pin, token);
    }

    private void complete(Booking booking, int actor, BookingStatus status, String action,
                          String detail, LocalDateTime now) {
        bookings.close(booking.id(), status, now);
        lockers.setStatus(booking.lockerId(), LockerStatus.AVAILABLE);
        bookings.log(booking.id(), actor, action, detail, now);
    }

    private static String digest(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BigDecimal rentalCharge(BigDecimal rate, int minutes) {
        return rate.multiply(BigDecimal.valueOf(minutes)).divide(BigDecimal.valueOf(60), 0, RoundingMode.HALF_UP);
    }

    private static void validMinutes(int minutes) {
        if (minutes < MIN_MINUTES || minutes > MAX_MINUTES) {
            throw new BusinessException("Thời lượng thuê phải từ 10 đến 720 phút.");
        }
    }

    private static BigDecimal charge(BigDecimal rate, long hours) {
        return rate.multiply(BigDecimal.valueOf(hours));
    }

    private static void validHours(int hours) {
        if (hours < 1 || hours > MAX_HOURS) {
            throw new BusinessException("Số giờ thuê phải từ 1 đến 12 giờ.");
        }
    }

    private static BusinessException unavailable() {
        return new BusinessException("Ngăn tủ không còn trống cho khung giờ này. Vui lòng chọn ngăn khác.");
    }

    private static BusinessException unknownBooking() {
        return new BusinessException("Không tìm thấy đơn thuê.");
    }
}
