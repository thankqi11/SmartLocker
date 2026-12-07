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
    public void reconcileExpired() {
        if (!ready()) {
            return;
        }
        for (BankPayment payment : bank.expired(time.now())) {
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
