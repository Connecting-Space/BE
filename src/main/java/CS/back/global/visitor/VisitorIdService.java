package CS.back.global.visitor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.UUID;

@Service
public class VisitorIdService {

    private final String secret;

    public VisitorIdService(@Value("${app.visitor.secret:default-secret}") String secret) {
        this.secret = secret;
    }

    public String generateVisitorId() {
        return UUID.randomUUID().toString();
    }

    public String sign(String visitorId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(), "HmacSHA256"));
            byte[] sig = mac.doFinal(visitorId.getBytes());
            return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public boolean verify(String visitorId, String signature) {
        if (visitorId == null || signature == null) return false;
        return sign(visitorId).equals(signature);
    }

}

