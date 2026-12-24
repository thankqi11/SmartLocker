package vn.smartlocker.service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import vn.smartlocker.model.BankPayment;

@Component
public class PayOsClient {
    private final RestClient api;
    private final String checksum;
    private final boolean enabled;
    private final boolean configured;

    public PayOsClient(@Value("${smartlocker.payment.mode}") String mode,
                       @Value("${smartlocker.payos.client-id}") String client,
                       @Value("${smartlocker.payos.api-key}") String key,
                       @Value("${smartlocker.payos.checksum-key}") String checksum,
                       @Value("${smartlocker.payos.base-url:https://api-merchant.payos.vn}") URI endpoint) {
        this.enabled = switch (mode) {
            case "demo" -> false;
            case "payos" -> true;
            default -> throw new IllegalArgumentException("SMARTLOCKER_PAYMENT_MODE phải là demo hoặc payos.");
        };
        this.configured = !client.isBlank() && !key.isBlank() && !checksum.isBlank();
        this.checksum = checksum;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4)).build());
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.api = RestClient.builder().baseUrl(endpoint.toString()).requestFactory(factory)
                .defaultHeader("x-client-id", client).defaultHeader("x-api-key", key).build();
    }

    public boolean enabled() { return enabled; }
    public boolean ready() { return enabled && configured; }

    public record Link(String id, String qr) {}
    public record Result(String status, long paid, long remaining) {
        public boolean settled(long amount) {
            return status.equals("PAID") && paid == amount && remaining == 0;
        }

        public boolean terminal() {
            return switch (status) {
                case "PAID", "CANCELLED", "EXPIRED", "FAILED" -> true;
                default -> false;
            };
        }
    }

    public Link create(BankPayment payment, String returnUrl) {
        String description = "SMARTLOCKER";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", payment.amount());
        body.put("cancelUrl", returnUrl);
        body.put("description", description);
        body.put("orderCode", payment.code());
        body.put("returnUrl", returnUrl);
        body.put("signature", sign("amount=" + payment.amount() + "&cancelUrl=" + returnUrl
                + "&description=" + description + "&orderCode=" + payment.code() + "&returnUrl=" + returnUrl));
        body.put("expiredAt", payment.expires().toEpochSecond(ZoneOffset.UTC));
        try {
            JsonNode data = data(api.post().uri("/v2/payment-requests").body(body).retrieve().body(JsonNode.class));
            String id = data.path("paymentLinkId").asText();
            String qr = data.path("qrCode").asText();
            if (!id.matches("[A-Za-z0-9-]{1,80}") || !matches(data, payment)
                    || !"VND".equals(data.path("currency").asText()) || !validQrAmount(qr, payment.amount())) {
                throw invalidResponse();
            }
            return new Link(id, qr);
        } catch (RestClientException e) {
            throw unavailable();
        }
    }

    public Result check(BankPayment payment) {
        try {
            JsonNode data = data(api.get().uri("/v2/payment-requests/{id}", payment.providerLink())
                    .retrieve().body(JsonNode.class));
            if (!payment.providerLink().equals(data.path("id").asText()) || !matches(data, payment)) {
                throw invalidResponse();
            }
            long paid = integer(data, "amountPaid");
            long remaining = integer(data, "amountRemaining");
            String state = data.path("status").asText();
            if (paid < 0 || !data.path("amountRemaining").isIntegralNumber()
                    || !data.path("amountRemaining").canConvertToLong() || state.isEmpty()) {
                throw invalidResponse();
            }
            return new Result(state, paid, remaining);
        } catch (RestClientException e) {
            throw unavailable();
        }
    }

    private static JsonNode data(JsonNode response) {
        if (response == null || !"00".equals(response.path("code").asText()) || !response.path("data").isObject()) {
            throw unavailable();
        }
        return response.path("data");
    }

    private static boolean matches(JsonNode data, BankPayment payment) {
        return integer(data, "orderCode") == payment.code()
                && integer(data, "amount") == payment.amount();
    }

    private static long integer(JsonNode data, String field) {
        JsonNode number = data.path(field);
        return number.isIntegralNumber() && number.canConvertToLong() ? number.longValue() : -1L;
    }

    private static boolean validQrAmount(String qr, long amount) {
        if (qr.isBlank() || qr.length() > 2048) {
            return false;
        }
        String currency = null;
        BigDecimal encodedAmount = null;
        try {
            for (int next = 0; next < qr.length();) {
                String field = qr.substring(next, next + 2);
                int length = Integer.parseInt(qr.substring(next + 2, next + 4));
                int start = next + 4;
                int end = start + length;
                if (length < 0 || end > qr.length()) {
                    return false;
                }
                if (field.equals("53")) { currency = qr.substring(start, end); }
                if (field.equals("54")) { encodedAmount = new BigDecimal(qr.substring(start, end)); }
                next = end;
            }
        } catch (IndexOutOfBoundsException | NumberFormatException invalid) {
            return false;
        }
        return "704".equals(currency) && encodedAmount != null
                && encodedAmount.compareTo(BigDecimal.valueOf(amount)) == 0;
    }

    private String sign(String content) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(checksum.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Không tạo được chữ ký payOS.", e);
        }
    }

    private static BusinessException invalidResponse() {
        return new BusinessException("Dữ liệu payOS không khớp với yêu cầu. Vui lòng liên hệ hỗ trợ.");
    }

    private static BusinessException unavailable() {
        return new BusinessException("Chưa nhận được phản hồi hợp lệ từ payOS. Vui lòng kiểm tra lại sau.");
    }
}
