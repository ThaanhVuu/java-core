package core.security.cryptographic.encoder;

import core.common.Guard;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class Sha256Encoder implements Encoder {
    private static final String ALGORITHM = "HmacSHA256";
    @Override
    public String encode(String raw) {
        Guard.notNullInvariant(raw, "raw");
        try {
            MessageDigest md = MessageDigest.getInstance(ALGORITHM);
            return HexFormat.of().formatHex(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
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