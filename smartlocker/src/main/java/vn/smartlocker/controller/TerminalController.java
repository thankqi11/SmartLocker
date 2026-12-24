package vn.smartlocker.controller;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.*;
import vn.smartlocker.service.*;

@Controller
@RequestMapping("/terminal")
public class TerminalController {
    private static final Pattern QR = Pattern.compile(
            "https?://[^?#\\s]+/rentals/([1-9][0-9]{0,8})#qr=([0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})");
    private final LockerDao lockers;
    private final BookingDao bookings;
    private final BookingService service;
    private final AppTime time;
    private final BankPaymentService payments;
    private final CodeView codes;

    public TerminalController(LockerDao lockers, BookingDao bookings, BookingService service, AppTime time,
                              BankPaymentService payments, CodeView codes) {
        this.payments = payments;
        this.codes = codes;
        this.lockers = lockers;
        this.bookings = bookings;
        this.service = service;
        this.time = time;
    }

    private record Preview(java.util.UUID key, BookingService.ExtensionAccess access, java.time.Instant until) {}

    @GetMapping
    public String screen(@RequestParam(required = false) Integer cabinet, Model model) {
        var cabinets = lockers.cabinets();
        model.addAttribute("cabinets", cabinets);
        if (!cabinets.isEmpty()) {
            Cabinet current = cabinets.stream().filter(c -> cabinet == null || c.id() == cabinet)
                    .findFirst().orElseThrow(() -> new BusinessException("Không tìm thấy cụm tủ."));
            var now = time.now();
            var doors = lockers.map(current.areaId(), now, now.plusMinutes(15).plusNanos(1_000_000), true)
                    .stream().filter(m -> Integer.valueOf(current.id()).equals(m.locker().cabinetId())).toList();
            var area = new Area(current.areaId(), current.area(), current.address());
            var waiting = new java.util.HashSet<Integer>();
            var advance = new java.util.HashSet<Integer>();
            for (var item : doors) {
                if (item.state() != LockerStatus.RESERVED) continue;
                if (bookings.atDoor(item.locker().id(), now).isPresent()) advance.add(item.locker().id());
                else waiting.add(item.locker().id());
            }
            model.addAttribute("waiting", waiting);
            model.addAttribute("advance", advance);
            model.addAttribute("pickupDoors", bookings.pickupDoors(current.id()));
            model.addAttribute("current", current);
            model.addAttribute("openDoors", bookings.openDoors(current.id()));
            model.addAttribute("rows", LockerCabinet.from(area, List.of(current), doors).get(0).rows());
        }
        return "terminal";
    }

    @PostMapping("/{action:open|close|return|extend}")
    @ResponseBody
    public ResponseEntity<Map<String,String>> open(jakarta.servlet.http.HttpServletRequest request, @RequestParam int cabinet,
            @PathVariable String action, @RequestParam(defaultValue = "0") int locker, @RequestParam(defaultValue = "0") int hours,
            @RequestParam(defaultValue = "0") long opening, @RequestParam(defaultValue = "false") boolean collected,
            @RequestParam(defaultValue = "") String preview, @RequestParam(defaultValue = "") String secret) {
        try {
            if ("close".equals(action)) {
                var door = service.closeDoor(cabinet, locker, opening, collected);
                return ResponseEntity.ok(Map.of("code", door.code()));
            }
            if ("extend".equals(action) && !preview.isBlank()) {
                var session = request.getSession();
                if (!(session.getAttribute("extension") instanceof Preview grant)
                        || !grant.key().toString().equals(preview) || !java.time.Instant.now().isBefore(grant.until())
                        || grant.access().locker() != locker || grant.access().cabinet() != cabinet)
                    throw new BusinessException("Phiên gia hạn đã hết hạn. Hãy xác thực lại.");
                var result = payments.extendAtDoor(grant.access(), hours, codes.root(request));
                session.removeAttribute("extension");
                return charge(result, true);
            }
            Integer booking = null;
            if (secret.length() > 1024) throw invalid();
            if (!secret.matches("[0-9]{6}")) {
                var match = QR.matcher(secret);
                if (!match.matches()) throw invalid();
                booking = Integer.valueOf(match.group(1));
                int actual = bookings.find(booking).orElseThrow(TerminalController::invalid).lockerId();
                if (locker != 0 && locker != actual) throw new BusinessException("QR không thuộc ngăn đã chọn.");
                locker = actual;
                secret = match.group(2);
            }
            if ("extend".equals(action)) {
                var access = service.previewExtension(cabinet, locker, booking, secret);
                var grant = new Preview(java.util.UUID.randomUUID(), access, java.time.Instant.now().plusSeconds(90));
                request.getSession().setAttribute("extension", grant);
                return ResponseEntity.ok(Map.of("preview", grant.key().toString(), "rate", access.rate().toPlainString(),
                        "limit", String.valueOf(access.limit()), "pending", String.valueOf(access.pending()),
                        "end", time.display(access.end())));
            }
            if ("return".equals(action))
                return charge(payments.returnAtDoor(cabinet, locker, booking, secret, codes.root(request)), false);
            var door = service.openAtDoor(cabinet, locker, booking, secret);
            return ResponseEntity.ok(Map.of("id", String.valueOf(door.id()), "code", door.code()));
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    private ResponseEntity<Map<String,String>> charge(BookingService.DoorReturn result, boolean extending) {
        var charge = result.payment();
        if (charge == null) return ResponseEntity.ok(Map.of("code", result.door().code()));
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(Map.of(
                "code", result.door().code(), "amount", String.valueOf(charge.amount()),
                "payment", String.valueOf(charge.code()), "token", charge.requestId(),
                "expires", time.display(charge.expires()),
                "hours", extending ? String.valueOf(charge.hours()) : "",
                "oldEnd", extending ? time.display(charge.start()) : "",
                "newEnd", extending ? time.display(charge.end()) : "",
                "remaining", String.valueOf(java.time.Duration.between(time.now(), charge.expires()).toMillis()),
                "image", codes.qrImage(charge.qr())));
    }

    @PostMapping("/collect")
    @ResponseBody
    public ResponseEntity<Map<String,String>> collect(@RequestParam int cabinet, @RequestParam long payment, @RequestParam String token) {
        try {
            return ResponseEntity.ok(Map.of("code", service.collect(cabinet, payment, token).code()));
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/payment")
    @ResponseBody
    public ResponseEntity<Map<String,String>> status(@RequestParam long payment, @RequestParam String token) {
        try {
            return ResponseEntity.ok(Map.of("state", payments.terminalStatus(payment, token)));
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    private static BusinessException invalid() {
        return new BusinessException("QR không hợp lệ. Hãy dùng mã mở tủ trong đơn thuê.");
    }
}
