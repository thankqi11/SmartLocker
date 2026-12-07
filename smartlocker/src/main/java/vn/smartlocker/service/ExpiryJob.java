package vn.smartlocker.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.smartlocker.dao.BookingDao;

@Component
public class ExpiryJob {
    private final BookingDao bookings;
    private final BookingService bookingService;
    private final AppTime time;

    public ExpiryJob(BookingDao bookings, BookingService bookingService, AppTime time) {
        this.bookings = bookings;
        this.bookingService = bookingService;
        this.time = time;
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 5_000)
    public void updateExpiredRentals() {
        for (int id : bookings.expiring(time.now())) {
            bookingService.expire(id);
        }
    }
}
