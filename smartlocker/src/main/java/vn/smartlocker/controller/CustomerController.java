package vn.smartlocker.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.dao.BankPaymentDao;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.*;
import vn.smartlocker.service.AppTime;
import vn.smartlocker.service.BankPaymentService;
import vn.smartlocker.service.BookingService;
import vn.smartlocker.service.BookingService.*;
import vn.smartlocker.service.BusinessException;

@Controller
public class CustomerController {
    private static final DateTimeFormatter FORM_CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FORM_START = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm");
    private static final DateTimeFormatter BOOKING_DAY = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private final BookingService service;
    private final BookingDao bookings;
    private final LockerDao lockers;
    private final AppTime time;
    private final CodeView codeView;
    private final BankPaymentService bankPayments;
    private final BankPaymentDao bank;

    public CustomerController(BookingService service, BookingDao bookings, LockerDao lockers,
                              AppTime time, CodeView codeView, BankPaymentService bankPayments, BankPaymentDao bank) {
        this.service = service;
        this.bookings = bookings;
        this.lockers = lockers;
        this.time = time;
        this.codeView = codeView;
        this.bankPayments = bankPayments;
        this.bank = bank;
    }

    @GetMapping("/find")
    public String find(@RequestParam(required = false) Integer area,
                       @RequestParam(defaultValue = "1") int cabinet,
                       @RequestParam(defaultValue = "") String size,
                       @RequestParam(defaultValue = "false") boolean availableOnly,
                       @RequestParam(defaultValue = "now") String mode,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
                       @RequestParam(required = false) Integer minutes,
                       @RequestParam(required = false) Integer hours, Model model) {
        int searchMinutes = minutes == null && hours == null
                ? BookingService.MIN_MINUTES : BookingService.requestedMinutes(minutes, hours);
        if (!size.isEmpty() && !Set.of("S", "M", "L").contains(size)) {
            throw new BusinessException("Kích cỡ tủ không hợp lệ.");
        }
        List<Area> areas = lockers.areas();
        Area selected = area == null ? areas.stream().findFirst().orElse(null)
                : areas.stream().filter(row -> row.id() == area).findFirst()
                        .orElseThrow(() -> new BusinessException("Không tìm thấy khu vực."));
        LocalDateTime firstMinute = time.nextMinute();
        LocalDateTime savedStart = start == null ? firstMinute : start;
        LocalDateTime formStart = LocalDateTime.of(
                startDate == null ? savedStart.toLocalDate() : startDate,
                startTime == null ? savedStart.toLocalTime() : startTime);
        model.addAttribute("areas", areas);
        model.addAttribute("selected", selected);
        model.addAttribute("start", formStart.format(FORM_START));
        model.addAttribute("startDate", formStart.toLocalDate());
        model.addAttribute("startTime", formStart.format(FORM_CLOCK));
        model.addAttribute("minimumDate", firstMinute.toLocalDate());
        model.addAttribute("size", size);
        model.addAttribute("availableOnly", availableOnly);
        model.addAttribute("mode", mode);
        if (selected != null) {
            try {
                if ("scheduled".equals(mode) && ((startDate == null) != (startTime == null))) {
                    throw new BusinessException("Hãy chọn cả ngày và giờ bắt đầu thuê.");
                }
                Slot slot = service.slot(mode, formStart, searchMinutes);
                Slot availability = service.availabilitySlot(slot, bankPayments.enabled());
                List<MapLocker> map = lockers.map(selected.id(), availability.start(), availability.end(), availability.immediate());
                List<LockerCabinet> cabinets = LockerCabinet.from(selected, lockers.cabinets(selected.id()), map);
                model.addAttribute("slot", slot);
                if (!cabinets.isEmpty()) {
                    int number = Math.max(1, Math.min(cabinet, cabinets.size()));
                    LockerCabinet current = cabinets.get(number - 1);
                    List<MapLocker> matches = current.lockers()
                            .filter(row -> size.isEmpty() || size.equalsIgnoreCase(row.locker().size().strip())).toList();
                    model.addAttribute("cabinet", current);
                    model.addAttribute("cabinetNumber", number);
                    model.addAttribute("cabinetCount", cabinets.size());
                    model.addAttribute("searchMinutes", searchMinutes);
                    model.addAttribute("lockerCount", matches.size());
                    model.addAttribute("available", matches.stream().filter(row -> row.state() == LockerStatus.AVAILABLE).count());
                }
            } catch (BusinessException e) {
                model.addAttribute("errorMessage", e.getMessage());
            }
        }
        return "find";
    }

    @GetMapping("/reserve")
    public String reserve(@AuthenticationPrincipal Viewer viewer, @RequestParam int locker, @RequestParam String mode,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
                          @RequestParam(required = false) Integer minutes, @RequestParam(required = false) Integer hours,
                          @RequestParam(required = false) UUID paymentRequest,
                          @RequestParam(defaultValue = "false") boolean editDuration,
                          HttpServletRequest request, Model model) {
        if (paymentRequest != null) {
            var existing = bookings.byCheckoutToken(paymentRequest.toString(), viewer.id(), locker);
            if (existing.isPresent()) {
                return rental(existing.get().id());
            }
        }
        int duration = BookingService.requestedMinutes(minutes, hours);
        boolean defaultDuration = minutes == null && hours == null;
        boolean choosingDuration = paymentRequest == null && (editDuration || defaultDuration);
        boolean bankEnabled = bankPayments.enabled();
        String formStart = start == null ? "" : start.format(FORM_START);
        model.addAttribute("mode", mode);
        model.addAttribute("start", formStart);
        model.addAttribute("duration", duration);

        Quote quote = null;
        if (!choosingDuration) {
            try {
                quote = service.quote(locker, service.slot(mode, start, duration), bankEnabled);
            } catch (BusinessException e) {
                if (paymentRequest != null) {
                    throw e;
                }
                model.addAttribute("errorMessage", e.getMessage());
                choosingDuration = true;
            }
        }
        if (choosingDuration) {
            model.addAttribute("choosingDuration", true);
            if ("scheduled".equals(mode)) {
                Locker details = lockers.find(locker).filter(row -> !row.archived())
                        .orElseThrow(() -> new BusinessException("Không tìm thấy ngăn tủ."));
                LocalDateTime selected = (start == null ? time.nextMinute() : start).truncatedTo(ChronoUnit.MINUTES);
                LocalDate day = selected.toLocalDate();
                LocalDateTime selectedUtc = time.utc(selected);
                List<BookingWindow> windows = service.availableWindows(details, day, bankEnabled);
                int durationLimit = windows.stream()
                        .filter(window -> !selectedUtc.isBefore(window.start())
                                && !selectedUtc.plusMinutes(BookingService.MIN_MINUTES).isAfter(window.end()))
                        .mapToInt(window -> (int) Math.min(BookingService.MAX_MINUTES,
                                ChronoUnit.MINUTES.between(selectedUtc, window.end())))
                        .findFirst().orElse(0);
                model.addAttribute("lockerDetails", details);
                model.addAttribute("start", selected.format(FORM_START));
                model.addAttribute("scheduledStart", selectedUtc);
                model.addAttribute("availabilityDate", day.format(BOOKING_DAY));
                model.addAttribute("availableWindows", windows);
                model.addAttribute("durationLimit", durationLimit);
                if (defaultDuration && durationLimit > 0) {
                    model.addAttribute("duration", Math.min(duration, durationLimit));
                }
            } else {
                Quote preview = service.quote(locker, service.slot(mode, start, BookingService.MIN_MINUTES), bankEnabled);
                model.addAttribute("lockerDetails", preview.locker());
                model.addAttribute("durationLimit", BookingService.MAX_MINUTES);
            }
            return "reserve";
        }

        UUID requestId = paymentRequest == null ? UUID.randomUUID() : paymentRequest;
        model.addAttribute("quote", quote);
        model.addAttribute("lockerDetails", quote.locker());
        model.addAttribute("lockerAddress", lockers.address(quote.locker().id()));
        model.addAttribute("scheduledStart", quote.slot().start());
        model.addAttribute("requestId", requestId);
        model.addAttribute("overdueGraceMinutes", BookingService.OVERDUE_GRACE_MINUTES);
        model.addAttribute("viaPaymentQr", paymentRequest != null);
        model.addAttribute("bankEnabled", bankEnabled);
        model.addAttribute("bankReady", bankPayments.ready());
        if (!bankEnabled && paymentRequest == null) {
            codeView.payment(model, request, quote, mode, formStart, requestId);
        }
        return "reserve";
    }

    @PostMapping("/reserve")
    public String reserve(@AuthenticationPrincipal Viewer viewer, @RequestParam int locker,
                          @RequestParam String mode,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
                          @RequestParam(required = false) Integer minutes, @RequestParam(required = false) Integer hours,
                          @RequestParam BigDecimal amount, @RequestParam UUID requestId,
                          HttpServletRequest request, RedirectAttributes flash) {
        int duration = BookingService.requestedMinutes(minutes, hours);
        try {
            if (bankPayments.enabled()) {
                long code = bankPayments.start(viewer.id(), locker, mode, start, duration, amount, requestId, codeView.root(request));
                return "redirect:/payments/" + code;
            }
            Receipt receipt = service.book(viewer.id(), locker, mode, start, duration, amount, requestId);
            if (receipt.credentials() == null) {
                flash.addFlashAttribute("notice", "Đơn thuê này đã được thanh toán.");
                return rental(receipt.id());
            }
            flash.addFlashAttribute("issued", receipt.credentials());
            return rental(receipt.id()) + "/credential";
        } catch (BusinessException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
            lockers.find(locker).filter(row -> !row.archived())
                    .ifPresent(row -> flash.addAttribute("area", row.areaId()));
            flash.addAttribute("mode", mode);
            if (start != null) {
                flash.addAttribute("start", start.format(FORM_START));
            }
            return "redirect:/find";
        }
    }

    @GetMapping("/rentals")
    public String rentals(@AuthenticationPrincipal Viewer viewer, @RequestParam(defaultValue = "all") String filter,
                          Model model) {
        List<Booking> all = bookings.forCustomer(viewer.id());
        model.addAttribute("bankPayments", bank.awaiting(viewer.id()));
        Map<Integer, BookingStatus> statuses = new LinkedHashMap<>();
        all.forEach(booking -> statuses.put(booking.id(), effective(booking)));
        model.addAttribute("filter", Set.of("all", "current", "history").contains(filter) ? filter : "all");
        model.addAttribute("rentalStatuses", statuses);
        model.addAttribute("bookings", switch (filter) {
            case "current" -> all.stream().filter(booking -> statuses.get(booking.id()).ongoing()).toList();
            case "history" -> all.stream().filter(booking -> !statuses.get(booking.id()).ongoing()).toList();
            default -> all;
        });
        return "rentals";
    }

    @GetMapping("/payments/{code}")
    public String payment(@AuthenticationPrincipal Viewer viewer, @PathVariable long code, Model model) {
        var payment = bankPayments.owned(code, viewer.id());
        if (payment.booking() != null) {
            return rental(payment.booking());
        }
        boolean qrActive = payment.pending() && time.now().isBefore(payment.expires());
        model.addAttribute("payment", payment);
        model.addAttribute("paymentAmount", BigDecimal.valueOf(payment.amount()));
        model.addAttribute("qrActive", qrActive);
        model.addAttribute("expiresTime", time.display(payment.expires()));
        if (qrActive) {
            model.addAttribute("bankQrImage", codeView.qrImage(payment.qr()));
        }
        return "bank-payment";
    }

    @PostMapping("/payments/{code}/check")
    public String checkPayment(@AuthenticationPrincipal Viewer viewer, @PathVariable long code,
                               RedirectAttributes flash) {
        try {
            Receipt receipt = bankPayments.check(code, viewer.id());
            if (receipt != null) {
                if (receipt.credentials() != null) {
                    flash.addFlashAttribute("issued", receipt.credentials());
                    return rental(receipt.id()) + "/credential";
                }
                return rental(receipt.id());
            }
            if (bankPayments.owned(code, viewer.id()).pending()) {
                flash.addFlashAttribute("notice", "payOS chưa xác nhận giao dịch đủ số tiền.");
            }
        } catch (BusinessException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/payments/" + code;
    }

    @PostMapping("/payments/{code}/status")
    @ResponseBody
    public Map<String, String> paymentStatus(@AuthenticationPrincipal Viewer viewer, @PathVariable long code,
                                            HttpServletRequest request, HttpServletResponse response) {
        try {
            Receipt receipt = bankPayments.check(code, viewer.id());
            if (receipt != null) {
                String destination = request.getContextPath() + "/rentals/" + receipt.id();
                if (receipt.credentials() != null) {
                    destination += "/credential";
                    RequestContextUtils.getOutputFlashMap(request).put("issued", receipt.credentials());
                    RequestContextUtils.saveOutputFlashMap(destination, request, response);
                }
                return Map.of("location", destination);
            }
            if (!bankPayments.owned(code, viewer.id()).pending()) {
                return Map.of("location", request.getContextPath() + "/payments/" + code);
            }
            return Map.of("status", "pending");
        } catch (BusinessException e) {
            return Map.of("status", "retry");
        }
    }

    @GetMapping("/rentals/{id}/credential")
    public String credentials(@AuthenticationPrincipal Viewer viewer, @PathVariable int id,
                              Model model, HttpServletRequest request) {
        Booking booking = service.owned(id, viewer.id());
        if (!(model.getAttribute("issued") instanceof Credentials credentials)) {
            return rental(id);
        }
        model.addAttribute("booking", booking);
        codeView.populate(model, request, id, credentials);
        return "credential";
    }

    @GetMapping("/rentals/{id}/assignment")
    @ResponseBody
    public Map<String, Object> assignment(@AuthenticationPrincipal Viewer viewer, @PathVariable int id) {
        Booking booking = service.owned(id, viewer.id());
        return Map.of("door", booking.lockerId(), "code", booking.locker(),
                "notice", booking.status().ongoing() ? bookings.assignmentNotice(id) : "");
    }

    @GetMapping("/rentals/{id}")
    public String detail(@AuthenticationPrincipal Viewer viewer, @PathVariable int id, Model model) {
        Booking booking = service.owned(id, viewer.id());
        LocalDateTime now = time.now();
        BookingStatus status = effective(booking);
        model.addAttribute("booking", booking);
        model.addAttribute("status", status);
        model.addAttribute("assignment", bookings.assignmentNotice(id));
        model.addAttribute("alertAvailable", status.ongoing() && now.isBefore(booking.end()));
        model.addAttribute("lockerAddress", lockers.address(booking.lockerId()));
        model.addAttribute("mayOpen", status.ongoing() && !now.isBefore(booking.start().minusMinutes(15))
                && now.isBefore(booking.end()));
        model.addAttribute("mayCancel", service.canCancel(booking, now));
        boolean bankPaid = bank.bankBooking(id);
        var openCharge = bank.openCharge(id).orElse(null);
        boolean canPay = !bankPaid || bankPayments.ready();
        BigDecimal feeDue = status.inUse() ? service.overdueFee(booking, now) : BigDecimal.ZERO;
        model.addAttribute("bankPaid", bankPaid);
        model.addAttribute("openCharge", openCharge);
        model.addAttribute("canPay", canPay);
        model.addAttribute("feeDue", feeDue);
        boolean collecting = status.inUse() && (bookings.hasEvent(id, "PICKUP") || bookings.hasEvent(id, "PICKUP_PAID"));
        model.addAttribute("collecting", collecting);
        model.addAttribute("mayReturn", !collecting && status.inUse() && (openCharge == null || openCharge.extensionUnderReview())
                && (feeDue.signum() == 0 || canPay));
        model.addAttribute("extensionHours", !collecting && canPay && openCharge == null && status == BookingStatus.OPENED
                ? service.remainingExtensionHours(booking) : 0);
        model.addAttribute("payments", bookings.payments(id));
        model.addAttribute("logs", bookings.logs(id));
        model.addAttribute("extensions", bookings.extensions(id));
        return "rental";
    }

    @PostMapping("/rentals/{id}/otp")
    @ResponseBody
    public org.springframework.http.ResponseEntity<Map<String,String>> otp(@AuthenticationPrincipal Viewer viewer, @PathVariable int id) {
        try {
            return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                    .body(Map.of("otp", service.oneTimePin(id, viewer.id())));
        } catch (BusinessException e) {
            return org.springframework.http.ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/rentals/{id}/open")
    public String open(@AuthenticationPrincipal Viewer viewer, @PathVariable int id,
                       @RequestParam String secret, @RequestParam(defaultValue = "false") boolean qr,
                       RedirectAttributes flash) {
        return after(id, flash, "Đã mô phỏng mở khóa. Phiên thuê vẫn tiếp tục.",
                () -> service.open(id, viewer.id(), secret.strip(), qr));
    }

    @PostMapping("/rentals/{id}/extend")
    public String extend(@AuthenticationPrincipal Viewer viewer, @PathVariable int id,
                         @RequestParam int hours,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
                         HttpServletRequest request, RedirectAttributes flash) {
        try {
            Long code = bankPayments.extend(id, viewer.id(), hours, end, codeView.root(request));
            if (code != null) {
                return "redirect:/payments/" + code;
            }
            flash.addFlashAttribute("notice", "Gia hạn thành công. Mã mở tủ dùng được đến giờ kết thúc mới.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        }
        return rental(id);
    }

    @PostMapping("/rentals/{id}/cancel")
    public String cancel(@AuthenticationPrincipal Viewer viewer, @PathVariable int id, RedirectAttributes flash) {
        return after(id, flash, "Đã hủy đơn và ghi nhận hoàn tiền mô phỏng.", () -> service.cancel(id, viewer.id()));
    }

    @PostMapping("/rentals/{id}/checkout")
    public String checkout(@AuthenticationPrincipal Viewer viewer, @PathVariable int id, @RequestParam String pin,
                           @RequestParam(required = false) BigDecimal fee,
                           HttpServletRequest request, RedirectAttributes flash) {
        try {
            Long code = bankPayments.checkout(id, viewer.id(), pin.strip(), fee, codeView.root(request));
            if (code != null) {
                return "redirect:/payments/" + code;
            }
            flash.addFlashAttribute("notice", "Đã trả tủ. Mã mở tủ đã hết hiệu lực.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        }
        return rental(id);
    }

    private BookingStatus effective(Booking booking) {
        if (!time.now().isBefore(booking.end())) {
            if (booking.status() == BookingStatus.OPENED) { return BookingStatus.OVERDUE; }
            if (booking.status() == BookingStatus.CONFIRMED) { return BookingStatus.COMPLETED; }
        }
        return booking.status();
    }

    private static String after(int id, RedirectAttributes flash, String notice, Runnable action) {
        try {
            action.run();
            flash.addFlashAttribute("notice", notice);
        } catch (BusinessException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        }
        return rental(id);
    }

    private static String rental(int id) { return "redirect:/rentals/" + id; }
}
