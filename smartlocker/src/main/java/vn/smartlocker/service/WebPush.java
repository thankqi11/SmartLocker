package vn.smartlocker.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Map;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.HttpClients;
import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import nl.martijndwars.webpush.*;

@Component
public class WebPush {
    private final ObjectMapper json;
    private PushService push;
    private String publicKey = "";

    public WebPush(ObjectMapper json, @Value("${SMARTLOCKER_PUSH_DIR:}") String dir,
                   @Value("${SMARTLOCKER_PUSH_CONTACT:}") String contact) {
        this.json = json;
        try {
            Security.addProvider(new BouncyCastleProvider());
            Path home = dir.isBlank() ? Path.of(System.getProperty("user.home"), ".smartlocker") : Path.of(dir);
            Path key = Files.createDirectories(home).resolve("vapid.key");
            var encoder = Base64.getUrlEncoder().withoutPadding();
            if (!Files.exists(key)) {
                var generator = KeyPairGenerator.getInstance("ECDH", "BC");
                generator.initialize(new ECGenParameterSpec("secp256r1"));
                var pair = generator.generateKeyPair();
                Files.writeString(key, encoder.encodeToString(Utils.encode((ECPrivateKey)pair.getPrivate())),
                        StandardOpenOption.CREATE_NEW);
            }
            var privateKey = (ECPrivateKey)Utils.loadPrivateKey(Files.readString(key).strip());
            ECPublicKey pub = Utils.loadPublicKey(privateKey);
            push = new PushService(new KeyPair(pub, privateKey),
                    contact.isBlank() ? "mailto:admin@smartlocker.local" : contact);
            publicKey = encoder.encodeToString(Utils.encode(pub));
        } catch (Exception e) {
            LoggerFactory.getLogger(getClass()).warn("Web Push unavailable ({})", e.getClass().getSimpleName());
        }
    }

    public String publicKey() { return publicKey; }

    public void validate(String endpoint, String key, String auth) {
        try {
            var uri = URI.create(endpoint);
            String host = uri.getHost();
            if (push != null && endpoint.length() <= 2048 && "https".equals(uri.getScheme())
                    && host != null && uri.getUserInfo() == null && uri.getPort() == -1 && uri.getFragment() == null
                    && uri.getPath().length() > 1 && (host.equals("fcm.googleapis.com")
                        || host.equals("updates.push.services.mozilla.com")
                        || host.equals("web.push.apple.com") || host.endsWith(".notify.windows.com"))
                    && key.length() <= 100 && auth.length() <= 32
                    && Base64.getUrlDecoder().decode(key).length == 65
                    && Base64.getUrlDecoder().decode(auth).length == 16 && Utils.loadPublicKey(key) != null) return;
        } catch (Exception ignored) {
            // Do not record a capability URL or client secret in logs.
        }
        throw new BusinessException("Đăng ký thông báo không hợp lệ hoặc trình duyệt chưa được hỗ trợ.");
    }

    public int send(String endpoint, String key, String auth, int booking, String body, int ttl) throws Exception {
        validate(endpoint, key, auth);
        byte[] bytes = json.writeValueAsString(Map.of("booking", booking, "body", body)).getBytes(StandardCharsets.UTF_8);
        var post = push.preparePost(new Notification(endpoint, key, auth, bytes, ttl), Encoding.AES128GCM);
        var config = RequestConfig.custom().setConnectTimeout(5000).setSocketTimeout(6000).build();
        try (var http = HttpClients.custom().disableRedirectHandling().disableAutomaticRetries()
                .setDefaultRequestConfig(config).build(); var response = http.execute(post)) {
            return response.getStatusLine().getStatusCode();
        }
    }
}
