package vn.smartlocker.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BankPayment(long code, int user, int locker, String requestId,
                          LocalDateTime start, LocalDateTime expires, int minutes, boolean immediate,
                          long amount, BigDecimal rate, BigDecimal overdueRate, String providerLink,
                          String qr, Long paidAmount, Integer booking, String state) {
    public LocalDateTime end() {
        return (immediate ? expires : start).plusMinutes(minutes);
    }

    public boolean pending() { return state.equals("PENDING"); }
}
