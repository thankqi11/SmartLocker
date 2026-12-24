package vn.smartlocker.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import vn.smartlocker.model.Models.PaymentType;

public record BankPayment(long code, int user, int locker, String requestId,
                          LocalDateTime start, LocalDateTime expires, int minutes, boolean immediate,
                          long amount, BigDecimal rate, BigDecimal overdueRate, String providerLink,
                          String qr, Long paidAmount, Integer booking, String state,
                          PaymentType purpose, Integer targetBooking) {
    public boolean rental() { return purpose == PaymentType.RENTAL; }

    public int hours() { return (minutes + 59) / 60; }

    public LocalDateTime end() {
        return (immediate ? expires : start).plusMinutes(minutes);
    }

    public boolean pending() { return state.equals("PENDING"); }

    public boolean extensionUnderReview() {
        return purpose == PaymentType.EXTENSION && state.equals("REVIEW");
    }
}
