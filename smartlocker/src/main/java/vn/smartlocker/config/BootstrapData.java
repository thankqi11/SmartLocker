package vn.smartlocker.config;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.smartlocker.dao.AccountDao;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.Area;
import vn.smartlocker.model.Models.CabinetLayout;
import vn.smartlocker.model.Models.Locker;
import vn.smartlocker.model.Models.LockerType;
import vn.smartlocker.service.AccountService;

@Component
public class BootstrapData implements ApplicationRunner {
    private final JdbcTemplate db;
    private final AccountDao accounts;
    private final LockerDao lockers;
    private final PasswordEncoder encoder;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean demo;

    public BootstrapData(JdbcTemplate db, AccountDao accounts, LockerDao lockers, PasswordEncoder encoder,
                         @Value("${smartlocker.admin.email}") String adminEmail,
                         @Value("${smartlocker.admin.password}") String adminPassword,
                         @Value("${smartlocker.seed-demo}") boolean demo) {
        this.db = db;
        this.accounts = accounts;
        this.lockers = lockers;
        this.encoder = encoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.demo = demo;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedType("S", "Túi nhỏ, vật dụng cá nhân", 10000, 15000);
        seedType("M", "Ba lô, túi xách", 15000, 20000);
        seedType("L", "Vali, túi du lịch", 22000, 30000);
        if (!adminPassword.isEmpty()) {
            String email = AccountService.validEmail(adminEmail);
            AccountService.validPassword(adminPassword);
            var existing = accounts.find(email);
            if (existing.isEmpty()) {
                accounts.insert(email, "Quản trị viên", null, encoder.encode(adminPassword), "ADMIN");
            } else if (!existing.get().role().equals("ADMIN")) {
                throw new IllegalStateException("Email cấu hình quản trị thuộc về một tài khoản khách hàng.");
            }
        }
        if (demo && lockers.areas().isEmpty()) {
            lockers.newArea("Bãi biển Quy Nhơn", "Đường Xuân Diệu, Quy Nhơn");
            lockers.newArea("Quảng trường Nguyễn Tất Thành", "Đường Nguyễn Tất Thành, Quy Nhơn");
            List<Area> areas = lockers.areas();
            List<LockerType> types = lockers.types();
            for (int a = 0; a < areas.size(); a++) {
                int count = a == 0 ? 12 : 8;
                for (int n = 1; n <= count; n++) {
                    int type = types.get((n - 1) % types.size()).id();
                    String code = "%s-%02d".formatted(a == 0 ? "A" : "B", n);
                    lockers.insert(areas.get(a).id(), type, code, n == 8 ? "MAINTENANCE" : "AVAILABLE", null, null);
                }
            }
        }
        if (demo) {
            seedDemoCabinets();
        }
    }

    private void seedDemoCabinets() {
        Map<String, Integer> types = lockers.types().stream().collect(Collectors.toMap(LockerType::name, LockerType::id));
        for (Area area : lockers.areas()) {
            switch (area.name()) {
                case "Bãi biển Quy Nhơn" -> installDemoCabinets(area, "A", 12, types, List.of(
                        new DemoCabinet("Cụm A1", "Quảng trường Tượng đài Chiến Thắng, đường Xuân Diệu, Quy Nhơn", CabinetLayout.MIXED),
                        new DemoCabinet("Cụm A2", "Công viên Mũi Tấn, đường Xuân Diệu, Quy Nhơn", CabinetLayout.UNIFORM)));
                case "Quảng trường Nguyễn Tất Thành" -> installDemoCabinets(area, "B", 8, types, List.of(
                        new DemoCabinet("Cụm B1", "Tượng đài Nguyễn Sinh Sắc – Nguyễn Tất Thành, đường Nguyễn Tất Thành, Quy Nhơn", CabinetLayout.UNIFORM)));
                default -> { }
            }
        }
    }

    private void installDemoCabinets(Area area, String prefix, int originalCount, Map<String, Integer> types,
                                     List<DemoCabinet> cabinets) {
        db.queryForObject("SELECT area_id FROM dbo.Areas WITH (UPDLOCK, HOLDLOCK) WHERE area_id = ?", Integer.class, area.id());
        if (!lockers.cabinets(area.id()).isEmpty()) {
            return;
        }
        List<Locker> original = lockers.inventory(area.id());
        if (original.size() != originalCount) {
            return;
        }
        Map<String, Deque<Locker>> bySize = new HashMap<>();
        List<String> originalSizes = List.of("S", "M", "L");
        for (int i = 0; i < originalCount; i++) {
            Locker locker = original.get(i);
            if (locker.archived() || !locker.code().equals("%s-%02d".formatted(prefix, i + 1))
                    || !locker.size().equals(originalSizes.get(i % originalSizes.size()))) {
                return;
            }
            bySize.computeIfAbsent(locker.size(), key -> new ArrayDeque<>()).addLast(locker);
        }
        int nextCode = originalCount + 1;
        for (DemoCabinet cabinet : cabinets) {
            int cabinetId = lockers.insertCabinet(area.id(), cabinet.name(), cabinet.address(), cabinet.layout());
            int position = 0;
            for (String size : cabinet.layout().positions()) {
                position++;
                Locker existing = bySize.get(size).pollFirst();
                if (existing != null) {
                    lockers.assignCabinetPosition(existing.id(), cabinetId, position);
                } else {
                    String code = "%s-%02d".formatted(prefix, nextCode++);
                    lockers.insert(area.id(), types.get(size), code, "AVAILABLE", cabinetId, position);
                }
            }
        }
    }

    private record DemoCabinet(String name, String address, CabinetLayout layout) {}

    private void seedType(String name, String description, int rate, int overdue) {
        db.update("""
                IF NOT EXISTS (SELECT 1 FROM dbo.LockerTypes WHERE type_name = ?)
                    INSERT dbo.LockerTypes (type_name, description, price_per_hour, overdue_per_hour)
                    VALUES (?, ?, ?, ?)
                """, name, name, description, BigDecimal.valueOf(rate), BigDecimal.valueOf(overdue));
    }
}
