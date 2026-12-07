package vn.smartlocker.controller;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.service.AppTime;
import vn.smartlocker.service.BusinessException;

@ControllerAdvice
public class WebSupport {
    private static final Map<String, String> ACTIONS = Map.of(
            "BOOKED", "Đặt tủ", "TEMP_OPEN", "Mở tủ", "EXTENSION", "Gia hạn",
            "CANCEL", "Hủy đơn", "CHECK_OUT", "Trả tủ", "RESET_PIN", "Cấp lại mã",
            "FORCE_CHECKOUT", "Thu hồi", "OVERDUE", "Quá hạn", "NO_SHOW", "Hết giờ");

    private final AmountFormat amountFormat = new AmountFormat();
    private final AppTime time;

    public WebSupport(AppTime time) { this.time = time; }

    @ModelAttribute
    void common(Model model, @AuthenticationPrincipal Viewer viewer) {
        model.addAttribute("viewer", viewer);
        model.addAttribute("appTime", time);
        model.addAttribute("amountFormat", amountFormat);
        model.addAttribute("actionLabels", ACTIONS);
    }

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String problem(BusinessException error, Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("problem", error.getMessage());
        return "problem";
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String invalidRequest(Model model) {
        model.addAttribute("problem", "Thông tin gửi lên không hợp lệ. Vui lòng kiểm tra lại.");
        return "problem";
    }

    public static class AmountFormat {
        public String display(BigDecimal value) {
            NumberFormat format = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
            format.setMaximumFractionDigits(2);
            return format.format(value) + " ₫";
        }
    }
}
