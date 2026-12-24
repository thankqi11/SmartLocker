package vn.smartlocker.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.config.SecurityConfig;
import vn.smartlocker.service.AccountService;
import vn.smartlocker.service.BusinessException;

@Controller
public class AccountController {
    private final AccountService accounts;

    public AccountController(AccountService accounts) { this.accounts = accounts; }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal Viewer viewer) {
        return viewer.admin() ? "redirect:/admin" : viewer.guest() ? "redirect:/rentals" : "forward:/find";
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal Viewer viewer, HttpServletRequest request, Model model) {
        if (viewer != null) {
            return destination(viewer);
        }
        var session = request.getSession(false);
        if (session != null) {
            model.addAttribute("loginEmail", session.getAttribute(SecurityConfig.FAILED_LOGIN_EMAIL));
            session.removeAttribute(SecurityConfig.FAILED_LOGIN_EMAIL);
        }
        return "login";
    }

    @GetMapping("/register")
    public String register(@AuthenticationPrincipal Viewer viewer) {
        return viewer == null ? "register" : destination(viewer);
    }

    @PostMapping("/register")
    public String register(@AuthenticationPrincipal Viewer viewer, @RequestParam String email,
                           @RequestParam String name, @RequestParam(defaultValue = "") String phone,
                           @RequestParam String password, @RequestParam String confirm,
                           Model model, RedirectAttributes flash) {
        if (viewer != null) {
            return destination(viewer);
        }
        try {
            if (!password.equals(confirm)) {
                throw new BusinessException("Hai mật khẩu nhập vào chưa khớp.");
            }
            accounts.register(email, name, phone, password);
        } catch (BusinessException error) {
            model.addAttribute("errorMessage", error.getMessage());
            model.addAttribute("email", email);
            model.addAttribute("fullName", name);
            model.addAttribute("phone", phone);
            return "register";
        }
        flash.addFlashAttribute("notice", "Tài khoản đã được tạo. Bạn có thể đăng nhập.");
        return "redirect:/login";
    }

    private static String destination(Viewer viewer) {
        return viewer.admin() ? "redirect:/admin" : "redirect:/";
    }
}
