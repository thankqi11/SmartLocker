package vn.smartlocker.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.smartlocker.dao.BankPaymentDao;
import vn.smartlocker.dao.BookingDao;
import vn.smartlocker.dao.LockerDao;
import vn.smartlocker.model.Models.CabinetLayout;
import vn.smartlocker.model.Models.Locker;
import vn.smartlocker.model.Models.LockerStatus;

@Service
public class LockerService {
    private static final BigDecimal MAX_RATE = new BigDecimal("99999999.99");
    private final LockerDao lockers;
    private final BookingDao bookings;
    private final BankPaymentDao bank;
    private final AppTime time;

    public LockerService(LockerDao lockers, BookingDao bookings, BankPaymentDao bank, AppTime time) {
        this.lockers = lockers;
        this.bookings = bookings;
        this.bank = bank;
        this.time = time;
    }

    public Locker get(int id) {
        return lockers.find(id).filter(locker -> !locker.archived())
                .orElseThrow(() -> new BusinessException("Không tìm thấy ngăn tủ."));
    }

    @Transactional
    public int save(Integer id, int area, int type, String code, String status, Integer cabinetId, Integer position) {
        code = code.strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9][A-Z0-9-]{0,49}")) {
            throw new BusinessException("Mã tủ chỉ dùng chữ cái A–Z, chữ số và dấu gạch ngang.");
        }
        if (!status.equals("AVAILABLE") && !status.equals("MAINTENANCE")) {
            throw new BusinessException("Trạng thái tủ không hợp lệ.");
        }
        if (cabinetId != null) {
            var cabinet = lockers.cabinets(area).stream().filter(row -> row.id() == cabinetId).findFirst()
                    .orElseThrow(() -> new BusinessException("Cụm tủ phải thuộc khu vực đã chọn."));
            var positions = cabinet.layout().positions();
            if (position == null || position < 1 || position > positions.size()) {
                throw new BusinessException("Chọn vị trí từ 1 đến " + positions.size() + " trong cụm tủ.");
            }
            String size = positions.get(position - 1);
            if (lockers.types().stream().noneMatch(row -> row.id() == type && row.name().equals(size))) {
                throw new BusinessException("Vị trí " + position + " dành cho ngăn cỡ " + size + ".");
            }
        } else if (position != null) {
            throw new BusinessException("Chọn cụm tủ để gán vị trí cho ngăn.");
        }
        try {
            if (id == null) {
                return lockers.insert(area, type, code, status, cabinetId, position);
            }
            Locker locker = editable(id);
            lockers.update(locker.id(), area, type, code, status, cabinetId, position);
            return locker.id();
        } catch (DuplicateKeyException e) {
            throw new BusinessException(cabinetId == null ? "Mã tủ đã tồn tại trong khu vực này."
                    : "Mã tủ hoặc vị trí trong cụm đã được sử dụng.");
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Khu vực hoặc kích cỡ tủ không hợp lệ.");
        }
    }

    @Transactional
    public void archive(int id) {
        editable(id);
        lockers.archive(id);
    }

    @Transactional
    public void archiveAll(List<Integer> ids) {
        if (ids.isEmpty()) {
            throw new BusinessException("Hãy chọn ít nhất một ngăn tủ để xóa.");
        }
        List<Integer> selected = ids.stream().distinct().sorted().toList();
        selected.forEach(this::editable);
        selected.forEach(lockers::archive);
    }

    public void rates(int type, BigDecimal price, BigDecimal overdue) {
        if (price.signum() <= 0 || overdue.signum() < 0 || price.scale() > 2 || overdue.scale() > 2
                || price.compareTo(MAX_RATE) > 0 || overdue.compareTo(MAX_RATE) > 0) {
            throw new BusinessException("Đơn giá không hợp lệ. Vui lòng nhập tối đa hai chữ số thập phân.");
        }
        if (lockers.rates(type, price, overdue) == 0) {
            throw new BusinessException("Không tìm thấy loại tủ.");
        }
    }

    public void newArea(String name, String address) {
        name = name.strip();
        address = address.strip();
        if (name.isEmpty() || name.length() > 150 || address.isEmpty() || address.length() > 255) {
            throw new BusinessException("Tên khu vực hoặc địa chỉ không hợp lệ.");
        }
        try {
            lockers.newArea(name, address);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("Tên khu vực đã tồn tại.");
        }
    }

    public void newCabinet(int area, String name, String address, CabinetLayout layout) {
        name = name.strip();
        address = address.strip();
        if (name.isEmpty() || name.length() > 100 || address.isEmpty() || address.length() > 255) {
            throw new BusinessException("Tên cụm hoặc địa chỉ không hợp lệ.");
        }
        try {
            lockers.insertCabinet(area, name, address, layout);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("Tên cụm đã tồn tại trong khu vực này.");
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Khu vực không hợp lệ.");
        }
    }

    private Locker editable(int id) {
        Locker locker = lockers.lock(id).filter(row -> !row.archived())
                .orElseThrow(() -> new BusinessException("Không tìm thấy ngăn tủ."));
        if (locker.status() == LockerStatus.OCCUPIED || bank.held(id) || bookings.ongoing(id, time.now())) {
            throw new BusinessException("Tủ còn đơn có hiệu lực. Chỉ có thể thay đổi tủ sau khi xử lý các đơn này.");
        }
        return locker;
    }
}
