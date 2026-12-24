package vn.smartlocker.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.dao.BankPaymentDao;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.BookingStatus;
import vn.smartlocker.model.Models.LockerStatus;
import vn.smartlocker.model.Models.Locker;
import vn.smartlocker.service.AppTime;
import vn.smartlocker.service.BookingService;
import vn.smartlocker.service.BookingService.Credentials;
import vn.smartlocker.service.BusinessException;
import vn.smartlocker.service.LockerService;
import vn.smartlocker.service.RevenueService;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private static final int LOCKERS_PER_PAGE = 15;
    private final LockerDao lockers;
    private final BookingDao bookings;
    private final LockerService lockerService;
    private final BookingService bookingService;
    private final RevenueService revenueService;
    private final AppTime time;
    private final CodeView codeView;
    private final BankPaymentDao bank;

    public AdminController(LockerDao lockers, BookingDao bookings, LockerService lockerService,
                           BookingService bookingService, RevenueService revenueService, AppTime time,
                           CodeView codeView, BankPaymentDao bank) {
        this.lockers = lockers;
        this.bookings = bookings;
        this.lockerService = lockerService;
        this.bookingService = bookingService;
        this.revenueService = revenueService;
        this.time = time;
        this.codeView = codeView;
        this.bank = bank;
    }

    @GetMapping
    public String dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate through,
            Model model) {
        LocalDate today = time.today();
        from = from == null ? today.withDayOfMonth(1) : from;
        through = through == null ? today : through;
        var all = lockers.all();
        model.addAttribute("from", from);
        model.addAttribute("through", through);
        model.addAttribute("lockerCount", all.size());
        model.addAttribute("occupiedCount", all.stream().filter(row -> row.status() == LockerStatus.OCCUPIED).count());
        model.addAttribute("maintenanceCount", all.stream().filter(row -> row.status() == LockerStatus.MAINTENANCE).count());
        model.addAttribute("report", revenueService.report(from, through));
        model.addAttribute("paymentsToReview", bank.review());
        return "dashboard";
    }

    @GetMapping("/rates")
    public String rates(Model model) {
        model.addAttribute("types", lockers.types());
        return "manage-rates";
    }

    @PostMapping("/rates")
    public String saveRates(@RequestParam Map<String, String> fields, RedirectAttributes flash) {
        return action("/admin/rates", flash, "Đã lưu đơn giá thuê theo kích cỡ tủ.",
                () -> lockerService.updateRates(fields));
    }

    @GetMapping("/lockers")
    public String lockers(@ModelAttribute("filter") LockerFilter filter,
                          @RequestParam(required = false) Integer edit, Model model, RedirectAttributes flash) {
        if (edit != null) {
            flash.addAllAttributes(filter.parameters());
            return "redirect:/admin/lockers/" + edit + "/edit";
        }
        List<Locker> matches = lockers.all().stream().filter(filter::matches).toList();
        int pageCount = Math.max(1, (matches.size() + LOCKERS_PER_PAGE - 1) / LOCKERS_PER_PAGE);
        int page = Math.min(filter.page(), pageCount);
        int offset = (page - 1) * LOCKERS_PER_PAGE;
        model.addAttribute("lockers", matches.subList(offset, Math.min(offset + LOCKERS_PER_PAGE, matches.size())));
        model.addAttribute("totalLockers", matches.size());
        model.addAttribute("currentPage", page);
        model.addAttribute("pageCount", pageCount);
        lockerOptions(new LockerFilter(filter.q(), filter.filterArea(), filter.filterType(), filter.filterCabinet(),
                filter.filterStatus(), page), model);
        model.addAttribute("lockerStatuses", List.of(LockerStatus.AVAILABLE, LockerStatus.OCCUPIED, LockerStatus.MAINTENANCE));
        return "manage-lockers";
    }

    @GetMapping({"/lockers/new", "/lockers/{id}/edit"})
    public String lockerForm(@PathVariable(required = false) Integer id, @ModelAttribute("filter") LockerFilter filter,
                             Model model) {
        LockerForm form = new LockerForm("", null, null, null, null, null);
        if (id != null) {
            Locker locker = lockerService.get(id);
            form = new LockerForm(locker.code(), locker.areaId(), locker.typeId(), locker.cabinetId(),
                    locker.cabinetPosition(), locker.status().name());
        }
        model.addAttribute("lockerForm", form);
        model.addAttribute("lockerId", id);
        lockerOptions(filter, model);
        return "locker-form";
    }

    @PostMapping(value = {"/lockers", "/lockers/{id}/edit"}, params = "!id")
    public String saveLocker(@PathVariable(required = false) Integer id, @ModelAttribute("lockerForm") LockerForm form,
                             @ModelAttribute("filter") LockerFilter filter,
                             Model model, RedirectAttributes flash) {
        int savedId;
        try {
            if (form.area() == null || form.type() == null || form.code() == null || form.code().isBlank()
                    || form.status() == null || form.status().isBlank()) {
                throw new BusinessException("Hãy nhập mã tủ và chọn khu vực, kích cỡ, trạng thái.");
            }
            savedId = lockerService.save(id, form.area(), form.type(), form.code(), form.status(), form.cabinet(), form.position());
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("lockerId", id);
            lockerOptions(filter, model);
            return "locker-form";
        }
        flash.addFlashAttribute("notice", id == null ? "Đã thêm ngăn tủ với ID " + savedId + "."
                : "Đã cập nhật ngăn tủ có ID " + savedId + ".");
        flash.addAllAttributes(filter.parameters());
        return "redirect:/admin/lockers";
    }

    @PostMapping("/lockers/delete")
    public String deleteLockers(@RequestParam(required = false) List<Integer> ids,
                                @ModelAttribute("filter") LockerFilter filter, RedirectAttributes flash) {
        flash.addAllAttributes(filter.parameters());
        return action("/admin/lockers", flash, "Đã xóa các ngăn tủ đã chọn khỏi danh mục.",
                () -> lockerService.archiveAll(ids == null ? List.of() : ids));
    }

    private void lockerOptions(LockerFilter filter, Model model) {
        model.addAttribute("filterParams", filter.parameters());
        model.addAttribute("areas", lockers.areas());
        model.addAttribute("cabinets", lockers.cabinets());
        model.addAttribute("types", lockers.types());
    }

    public record LockerForm(String code, Integer area, Integer type, Integer cabinet,
                             Integer position, String status) {}

    public record LockerFilter(String q, Integer filterArea, Integer filterType, Integer filterCabinet,
                               LockerStatus filterStatus, Integer page) {
        public LockerFilter {
            q = q == null ? "" : q.strip();
            page = page == null ? 1 : Math.max(page, 1);
        }

        boolean matches(Locker locker) {
            return (q.isEmpty() || Integer.toString(locker.id()).equals(q)
                    || locker.code().toUpperCase(Locale.ROOT).contains(q.toUpperCase(Locale.ROOT)))
                    && (filterArea == null || filterArea == locker.areaId())
                    && (filterType == null || filterType == locker.typeId())
                    && (filterCabinet == null || filterCabinet.equals(locker.cabinetId()))
                    && (filterStatus == null || filterStatus == locker.status());
        }

        Map<String, Object> parameters() {
            Map<String, Object> parameters = new LinkedHashMap<>();
            if (!q.isEmpty()) parameters.put("q", q);
            if (filterArea != null) parameters.put("filterArea", filterArea);
            if (filterType != null) parameters.put("filterType", filterType);
            if (filterCabinet != null) parameters.put("filterCabinet", filterCabinet);
            if (filterStatus != null) parameters.put("filterStatus", filterStatus);
            if (page > 1) parameters.put("page", page);
            return parameters;
        }
    }

    @PostMapping("/lockers/{id}/delete")
    public String deleteLocker(@PathVariable int id, RedirectAttributes flash) {
        return action("/admin/lockers", flash, "Đã xóa ngăn tủ khỏi danh mục.", () -> lockerService.archive(id));
    }

    @GetMapping("/rentals")
    public String rentals(@RequestParam(defaultValue = "") String status, Model model) {
        if (!status.isEmpty()) {
            try {
                BookingStatus.valueOf(status);
            } catch (IllegalArgumentException error) {
                throw new BusinessException("Trạng thái đơn không hợp lệ.");
            }
        }
        model.addAttribute("selectedStatus", status);
        model.addAttribute("statuses", BookingStatus.values());
        model.addAttribute("bookings", bookings.forAdmin(status));
        return "manage-rentals";
    }

    @GetMapping("/rentals/{id}")
    public String rental(@PathVariable int id, Model model, HttpServletRequest request) {
        var booking = bookings.find(id).orElseThrow(() -> new BusinessException("Không tìm thấy đơn thuê."));
        LocalDateTime now = time.now();
        model.addAttribute("booking", booking);
        model.addAttribute("mayForce", bookingService.canForce(booking, now));
        model.addAttribute("mayReset", booking.status().ongoing()
                && (booking.status() != BookingStatus.CONFIRMED || now.isBefore(booking.end())));
        model.addAttribute("payments", bookings.payments(id));
        model.addAttribute("logs", bookings.logs(id));
        model.addAttribute("extensions", bookings.extensions(id));
        if (model.getAttribute("issued") instanceof Credentials credentials) {
            codeView.populate(model, request, id, credentials);
        }
        return "manage-rental";
    }

    @PostMapping("/rentals/{id}/reset")
    public String reset(@AuthenticationPrincipal Viewer admin, @PathVariable int id, RedirectAttributes flash) {
        try {
            flash.addFlashAttribute("issued", bookingService.reset(id, admin.id()));
            flash.addFlashAttribute("notice", "Đã cấp mã mới. Hãy gửi mã cho khách hàng của đơn này.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/rentals/" + id;
    }

    @PostMapping("/rentals/{id}/force")
    public String force(@AuthenticationPrincipal Viewer admin, @PathVariable int id,
                        @RequestParam String reason, RedirectAttributes flash) {
        return action("/admin/rentals/" + id, flash, "Đã thu hồi và giải phóng ngăn tủ.",
                () -> bookingService.force(id, admin.id(), reason));
    }

    private String action(String path, RedirectAttributes flash, String notice, Runnable task) {
        try {
            task.run();
            flash.addFlashAttribute("notice", notice);
        } catch (BusinessException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:" + path;
    }
}
