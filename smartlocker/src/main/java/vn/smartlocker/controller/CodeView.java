package vn.smartlocker.controller;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.UUID;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import vn.smartlocker.service.BookingService.Credentials;
import vn.smartlocker.service.BookingService.Quote;

@Component
public class CodeView {
    private final String publicUrl;

    public CodeView(@Value("${smartlocker.public-url:}") String publicUrl) {
        this.publicUrl = publicUrl.strip().replaceFirst("/+$", "");
    }

    public void populate(Model model, HttpServletRequest request, int booking, Credentials credentials) {
        String url = root(request) + "/rentals/" + booking + "#qr=" + credentials.token();
        model.addAttribute("qrImage", qrImage(url));
        model.addAttribute("qrUrl", url);
    }

    public void payment(Model model, HttpServletRequest request, Quote quote, String mode, String start,
                        UUID requestId) {
        String url = UriComponentsBuilder.fromUriString(root(request))
                .path("/reserve")
                .queryParam("locker", quote.locker().id())
                .queryParam("mode", mode)
                .queryParam("start", start)
                .queryParam("minutes", quote.slot().minutes())
                .queryParam("paymentRequest", requestId)
                .build().encode().toUriString();
        model.addAttribute("paymentQrImage", qrImage(url));
        model.addAttribute("paymentQrUrl", url);
    }

    String root(HttpServletRequest request) {
        return publicUrl.isEmpty()
                ? ServletUriComponentsBuilder.fromContextPath(request).build().toUriString()
                : publicUrl;
    }

    String qrImage(String url) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 224, 224),
                    "PNG", output);
            return Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (IOException | WriterException e) {
            throw new IllegalStateException("Không tạo được ảnh QR.", e);
        }
    }
}
