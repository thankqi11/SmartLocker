package vn.smartlocker.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.smartlocker.dao.BankPaymentDao;
import vn.smartlocker.model.BankPayment;
import vn.smartlocker.service.BookingService.Receipt;

@Service
public class BankPaymentService {
    private final BankPaymentDao bank;
    private final BookingService bookings;
    private final PayOsClient payOs;
    private final AppTime time;

    public BankPaymentService(BankPaymentDao bank, BookingService bookings, PayOsClient payOs, AppTime time) {
        this.bank = bank;
        this.bookings = bookings;
        this.payOs = payOs;
        this.time = time;
    }

    public boolean enabled() { return payOs.enabled(); }
    public boolean ready() { return payOs.ready(); }

    @Transactional
    public long start(int user, int locker, String mode, LocalDateTime start, int minutes,
                      BigDecimal amount, UUID token, String baseUrl) {
        requireReady();
        BankPayment payment = bookings.holdBankPayment(user, locker, mode, start, minutes, amount, token);
        return attach(payment, baseUrl);
    }

    @Transactional
    public Long extend(int id, int user, int hours, LocalDateTime end, String baseUrl) {
        return attach(bookings.extend(id, user, hours, end), baseUrl);
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public Long checkout(int id, int user, String pin, BigDecimal approvedFee, String baseUrl) {
        return attach(bookings.checkout(id, user, pin, approvedFee), baseUrl);
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public BookingService.DoorReturn returnAtDoor(int cabinet, int locker, Integer booking,
                                                String secret, String baseUrl) {
        return attachTerminal(bookings.returnAtDoor(cabinet, locker, booking, secret), baseUrl, "Phí quá hạn");
    }

    @Transactional(noRollbackFor = BusinessException.InvalidCode.class)
    public BookingService.DoorReturn extendAtDoor(BookingService.ExtensionAccess access, int hours, String baseUrl) {
        return attachTerminal(bookings.extendAtDoor(access, hours), baseUrl, "Phí gia hạn");
    }

    private BookingService.DoorReturn attachTerminal(BookingService.DoorReturn result, String baseUrl, String label) {
        if (result.payment() == null) return result;
        try {
            long code = attach(result.payment(), baseUrl);
            return new BookingService.DoorReturn(result.door(), bank.find(code).orElseThrow());
        } catch (BusinessException unavailable) {
            String amount = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("vi-VN"))
                    .format(result.payment().amount());
            throw new BusinessException(label + " " + amount + " ₫. " + unavailable.getMessage());
        }
    }

    // The random checkout token is issued only after successful PIN or QR verification.
    public String terminalStatus(long code, String token) {
        BankPayment payment = bank.find(code)
                .filter(p -> !p.rental()
                        && p.requestId().equals(token))
                .orElseThrow(() -> new BusinessException("Phiên thanh toán không hợp lệ."));
        if (payment.pending()) {
            check(code, payment.user());
            payment = bank.find(code).orElseThrow();
        }
        return payment.state();
    }

    private Long attach(BankPayment payment, String baseUrl) {
        if (payment == null) {
            return null;
        }
        requireReady();
        if (payment.providerLink() == null) {
            var link = payOs.create(payment, baseUrl + "/payments/" + payment.code());
            bank.attached(payment.code(), link.id(), link.qr());
        }
        return payment.code();
    }

    public BankPayment owned(long id, int user) {
        return bank.find(id).filter(payment -> payment.user() == user)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu thanh toán."));
    }

    public Receipt check(long id, int user) {
        BankPayment payment = owned(id, user);
        if (payment.booking() != null) {
            return new Receipt(payment.booking(), null);
        }
        if (!payment.pending()) {
            return null;
        }
        requireReady();
        return bookings.finishBankPayment(payment, payOs.check(payment), true);
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void reconcilePayments() {
        if (!ready()) {
            return;
        }
        for (BankPayment payment : bank.toReconcile(time.now())) {
            try {
                bookings.finishBankPayment(payment, payOs.check(payment), false);
            } catch (BusinessException unavailable) {
                // A payment hold stays in place until payOS can confirm a terminal result.
            }
        }
    }

    private void requireReady() {
        if (!ready()) {
            throw new BusinessException("Thanh toán ngân hàng chưa được cấu hình.");
        }
    }
}
