package vn.smartlocker.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.service.SupportService;

@Controller
@RequestMapping("/support")
public class SupportController {
    private final SupportService support;
    private final BookingDao bookings;

    public SupportController(SupportService support, BookingDao bookings) {
        this.support = support;
        this.bookings = bookings;
    }

    @GetMapping
    public String list(@AuthenticationPrincipal Viewer viewer, @RequestParam(required=false) Integer booking,
                       @RequestParam(defaultValue="") String state, Model model) {
        if (!viewer.admin()) model.addAttribute("orders", bookings.forCustomer(viewer.id()));
        model.addAttribute("selectedBooking", booking);
        model.addAttribute("categories", SupportService.CATEGORIES);
        model.addAttribute("states", SupportService.STATES);
        model.addAttribute("filter", state);
        model.addAttribute("tickets", support.list(viewer, state));
        return "support";
    }

    @PostMapping
    public String create(@AuthenticationPrincipal Viewer viewer, @RequestParam(required=false) Integer booking,
                         @RequestParam String category, @RequestParam String body) {
        return "redirect:/support/" + support.create(viewer, booking, category, body);
    }

    @GetMapping("/{id}")
    public String detail(@AuthenticationPrincipal Viewer viewer, @PathVariable int id, Model model) {
        model.addAttribute("ticket", support.ticket(viewer, id));
        model.addAttribute("messages", support.conversation(viewer, id));
        model.addAttribute("states", SupportService.STATES);
        return "ticket";
    }

    @PostMapping("/{id}")
    public String respond(@AuthenticationPrincipal Viewer viewer, @PathVariable int id, @RequestParam String action,
                          @RequestParam(defaultValue="") String body) {
        support.respond(viewer, id, action, body);
        return "redirect:/support/" + id;
    }
}
