package vn.smartlocker.controller;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.dao.*;
import vn.smartlocker.model.Models.Account;
import vn.smartlocker.service.*;
import vn.smartlocker.service.BookingService.Quote;

/** A public handoff never contains the private key used to recover a paid order. */
@Controller
public class GuestController {
    private record Ticket(int cabinet, Quote quote, UUID requestId, Instant until) {}
    private final Map<UUID, Ticket> invites = new ConcurrentHashMap<>();
    private final BookingService service;
    private final BankPaymentService payments;
    private final BookingDao bookings;
    private final BankPaymentDao bank;
    private final AccountDao accounts;
    private final LockerDao lockers;
    private final CodeView codes;

    public GuestController(BookingService service, BankPaymentService payments, BookingDao bookings,
            BankPaymentDao bank, AccountDao accounts, LockerDao lockers, CodeView codes) {
        this.service = service;
        this.payments = payments;
        this.bookings = bookings;
        this.bank = bank;
        this.accounts = accounts;
        this.lockers = lockers;
        this.codes = codes;
    }

    @Scheduled(fixedDelay = 30000)
    public void expire() {
        invites.values().removeIf(t -> !Instant.now().isBefore(t.until()));
    }

    @PostMapping("/terminal/invite")
    @ResponseBody
    public ResponseEntity<Map<String,String>> invite(@RequestParam int cabinet, @RequestParam int locker,
            @RequestParam int minutes, HttpServletRequest request) {
        try {
            var quote = service.quote(locker, service.slot("now", null, minutes), payments.enabled());
            if (!Integer.valueOf(cabinet).equals(quote.locker().cabinetId())) throw invalid();
            if (payments.enabled() && !payments.ready()) throw new BusinessException("Chưa cấu hình thanh toán.");
            UUID key = UUID.randomUUID();
            String url = codes.root(request) + "/guest#claim=" + key;
            var session = request.getSession();
            synchronized (session) {
                if (session.getAttribute("invite") instanceof UUID old) invites.remove(old);
                if (invites.size() >= 1000) throw new BusinessException("Vui lòng thử lại sau.");
                session.setAttribute("invite", key);
                invites.put(key, new Ticket(cabinet, quote, UUID.randomUUID(), Instant.now().plusSeconds(180)));
            }
            return ResponseEntity.ok(Map.of("image", codes.qrImage(url), "url", url, "key", key.toString(),
                    "amount", quote.amount().toPlainString()));
        } catch (BusinessException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/terminal/invite/status")
    @ResponseBody
    public Map<String,Boolean> status(@RequestParam UUID key, @RequestParam(defaultValue="false") boolean cancel,
                                      HttpSession session) {
        if (!key.equals(session.getAttribute("invite"))) return Map.of("active", false);
        if (cancel) invites.remove(key);
        return Map.of("active", invites.containsKey(key));
    }

    @GetMapping("/guest")
    public String landing() { return "guest"; }

    @PostMapping("/guest/claim")
    public String claim(@RequestParam UUID key, HttpSession session, @AuthenticationPrincipal Viewer viewer) {
        if (viewer != null && (viewer.admin() || viewer.guest()))
            throw new BusinessException("Hãy mở liên kết ở trình duyệt riêng để giữ phiên hiện tại.");
        Ticket t = invites.remove(key);
        if (t == null || !Instant.now().isBefore(t.until())) throw invalid();
        session.setAttribute("guestTicket", t);
        return "redirect:/guest/order";
    }

    private Ticket ticket(HttpSession session) {
        if (session.getAttribute("guestTicket") instanceof Ticket t && Instant.now().isBefore(t.until())) return t;
        throw invalid();
    }

    @GetMapping("/guest/order")
    public String order(HttpSession session, Model model) {
        Ticket t = ticket(session);
        model.addAttribute("quote", t.quote());
        model.addAttribute("address", lockers.address(t.quote().locker().id()));
        model.addAttribute("requestId", t.requestId());
        model.addAttribute("bankEnabled", payments.enabled());
        return "guest";
    }

    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/guest/pay")
    public String pay(@RequestParam UUID requestId, @AuthenticationPrincipal Viewer viewer, HttpServletRequest request,
                      HttpServletResponse response, RedirectAttributes flash) {
        var session = request.getSession();
        Ticket t;
        synchronized (session) {
            t = ticket(session);
            if (!t.requestId().equals(requestId) || (viewer != null && (viewer.admin() || viewer.guest()))) throw invalid();
            session.removeAttribute("guestTicket");
        }
        var q = t.quote();
        int locker = q.locker().id();
        int minutes = q.slot().minutes();
        BigDecimal amount = q.amount();
        var current = service.quote(locker, service.slot("now", null, minutes), payments.enabled());
        if (!Integer.valueOf(t.cabinet()).equals(current.locker().cabinetId())
                || current.amount().compareTo(amount) != 0 || current.locker().overdue().compareTo(q.locker().overdue()) != 0)
            throw invalid();
        // Create an isolated owner for this order only. A failed checkout rolls the insert back.
        UUID key = UUID.randomUUID();
        Account guest = null;
        if (viewer == null) {
            String email = UUID.randomUUID() + "@guest.invalid";
            accounts.insert(email, "Khách vãng lai", null, "!guest:" + digest(key), "CUSTOMER");
            guest = accounts.find(email).orElseThrow();
        }
        int user = guest == null ? viewer.id() : guest.id();
        String destination;
        if (payments.enabled()) {
            long code = payments.start(user, locker, "now", null, minutes, amount, requestId, codes.root(request));
            destination = "redirect:/payments/" + code;
        } else {
            var receipt = service.book(user, locker, "now", null, minutes, amount, requestId);
            flash.addFlashAttribute("issued", receipt.credentials());
            destination = "redirect:/rentals/" + receipt.id() + "/credential";
        }
        if (guest != null) signIn(guest, key, request, response);
        return destination;
    }

    @PostMapping("/guest/resume")
    public String resume(@RequestParam UUID key, HttpServletRequest request, HttpServletResponse response,
                         @AuthenticationPrincipal Viewer viewer) {
        var guest = accounts.guest(digest(key)).orElseThrow(GuestController::invalid);
        if (viewer != null && viewer.id() != guest.id()) throw new BusinessException("Mở liên kết ở trình duyệt riêng.");
        var active = bookings.forCustomer(guest.id()).stream().filter(b -> b.status().ongoing()).findFirst();
        var pending = bank.awaiting(guest.id());
        if (active.isEmpty() && pending.isEmpty()) throw invalid();
        signIn(guest, key, request, response);
        return active.isPresent() ? "redirect:/rentals/" + active.get().id() : "redirect:/rentals";
    }

    private Viewer signIn(Account guest, UUID key, HttpServletRequest request, HttpServletResponse response) {
        var user = new Viewer(guest);
        user.eraseCredentials();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        request.getSession();
        request.changeSessionId();
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);
        request.getSession().setAttribute("guestKey", key.toString());
        return user;
    }

    private static String digest(UUID key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(key.toString().getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private static BusinessException invalid() {
        return new BusinessException("Liên kết đã sử dụng, hết hạn hoặc thông tin tủ đã thay đổi. Hãy tạo mã mới tại tủ.");
    }
}
