package core.security.cryptographic.encoder;

import core.common.Guard;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.security.MessageDigest;

public final class HmacEncoder implements Encoder {
    private static final String ALGORITHM = "HmacSHA256";
    private final SecretKeySpec key;

    public HmacEncoder(String secret) {
        Guard.notNullInvariant(secret, "secret");
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    @Override
    public String encode(String raw) {
        Guard.notNullInvariant(raw, "raw");
        try {
            Mac mac = Mac.getInstance(ALGORITHM);   // Mac không thread-safe, tạo mới mỗi lần
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC failed", e);
        }
    }

    @Override
    public boolean matches(String raw, String hashed) {
        if (raw == null || hashed == null) return false;
        return MessageDigest.isEqual(
                encode(raw).getBytes(StandardCharsets.UTF_8),
                hashed.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }
}