package vn.smartlocker.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.model.Models.Payment;
import vn.smartlocker.model.Models.PaymentType;
import vn.smartlocker.model.Models.Revenue;

import java.util.List;

@Service
public class RevenueService {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    public record Report(Revenue total, List<Revenue> days) {}

    private final BookingDao bookings;
    private final AppTime time;

    public RevenueService(BookingDao bookings, AppTime time) {
        this.bookings = bookings;
        this.time = time;
    }

    public Report report(LocalDate from, LocalDate through) {
        long days = ChronoUnit.DAYS.between(from, through);
        if (days < 0 || days >= 366) {
            throw new BusinessException("Hãy chọn khoảng ngày hợp lệ, tối đa 366 ngày.");
        }
        List<Payment> payments = bookings.revenue(time.utc(from.atStartOfDay()),
                time.utc(through.plusDays(1).atStartOfDay()));
        Map<LocalDate, Totals> daily = new TreeMap<>(java.util.Comparator.reverseOrder());
        Totals overall = new Totals();
        for (Payment payment : payments) {
            daily.computeIfAbsent(time.localDay(payment.at()), date -> new Totals()).add(payment);
            overall.add(payment);
        }
        return new Report(overall.row("Tổng cộng"),
                daily.entrySet().stream().map(entry -> entry.getValue().row(entry.getKey().format(DAY))).toList());
    }

    private static class Totals {
        private final EnumMap<PaymentType, BigDecimal> amounts = new EnumMap<>(PaymentType.class);
        private int count;

        void add(Payment payment) {
            amounts.merge(payment.type(), payment.amount(), BigDecimal::add);
            if (payment.type() == PaymentType.RENTAL) { count++; }
        }

        Revenue row(String label) {
            BigDecimal rent = get(PaymentType.RENTAL);
            BigDecimal extension = get(PaymentType.EXTENSION);
            BigDecimal overdue = get(PaymentType.OVERDUE);
            BigDecimal refunds = get(PaymentType.REFUND);
            return new Revenue(label, rent, extension, overdue, refunds,
                    rent.add(extension).add(overdue).subtract(refunds), count);
        }

        private BigDecimal get(PaymentType type) { return amounts.getOrDefault(type, BigDecimal.ZERO); }
    }
}
