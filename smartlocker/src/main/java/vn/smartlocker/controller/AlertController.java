package vn.smartlocker.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.service.*;

@Controller
@RequestMapping("/rentals/{id}/alerts")
public class AlertController {
    private final BookingService bookings;
    private final RentalAlerts alerts;
    private final WebPush push;

    public AlertController(BookingService bookings, RentalAlerts alerts, WebPush push) {
        this.bookings = bookings;
        this.alerts = alerts;
        this.push = push;
    }

    @GetMapping
    public String page(@PathVariable int id, @AuthenticationPrincipal Viewer viewer, Model model) {
        model.addAttribute("booking", bookings.owned(id, viewer.id()));
        model.addAttribute("settings", alerts.settings(id));
        model.addAttribute("mailReady", alerts.mailReady());
        model.addAttribute("publicKey", push.publicKey());
        return "alerts";
    }

    @PostMapping
    public String update(@PathVariable int id, @AuthenticationPrincipal Viewer viewer, @RequestParam String channel,
                         @RequestParam boolean enable, @RequestParam(defaultValue="") String email,
                         @RequestParam(defaultValue="") String endpoint, @RequestParam(defaultValue="") String key,
                         @RequestParam(defaultValue="") String auth, RedirectAttributes redirect) {
        var booking = bookings.owned(id, viewer.id());
        alerts.configure(booking, channel, enable, viewer.guest() ? email : booking.email(), endpoint, key, auth);
        redirect.addFlashAttribute("alertResult", enable ? "Đã bật thông báo cho đơn này." : "Đã tắt kênh thông báo.");
        return "redirect:/rentals/" + id + "/alerts";
    }
}
