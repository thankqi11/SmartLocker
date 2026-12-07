package vn.smartlocker.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import vn.smartlocker.dao.AccountDao;

@Service
public class AccountService {
    private final AccountDao accounts;
    private final PasswordEncoder encoder;

    public AccountService(AccountDao accounts, PasswordEncoder encoder) {
        this.accounts = accounts;
        this.encoder = encoder;
    }

    public void register(String email, String name, String phone, String password) {
        email = validEmail(email);
        name = name.strip();
        phone = phone.strip();
        if (name.isEmpty() || name.length() > 100) {
            throw new BusinessException("Họ và tên phải có từ 1 đến 100 ký tự.");
        }
        if (!phone.isEmpty() && !phone.matches("[0-9+(). -]{6,20}")) {
            throw new BusinessException("Số điện thoại không hợp lệ.");
        }
        validPassword(password);
        try {
            accounts.insert(email, name, phone.isEmpty() ? null : phone, encoder.encode(password), "CUSTOMER");
        } catch (DuplicateKeyException e) {
            throw new BusinessException("Email này đã được đăng ký.");
        }
    }

    public static String validEmail(String email) {
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 255 || !normalized.matches("[\\w.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9.-]+\\.[a-z]{2,}")) {
            throw new BusinessException("Địa chỉ email không hợp lệ.");
        }
        return normalized;
    }

    public static void validPassword(String password) {
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("Mật khẩu cần ít nhất 8 ký tự và tối đa 72 byte UTF-8.");
        }
    }
}
