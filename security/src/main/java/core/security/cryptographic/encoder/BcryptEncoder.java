package core.security.cryptographic.encoder;

import core.common.Guard;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class BcryptEncoder implements Encoder {
    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder();

    @Override
    public String encode(String raw) {
        Guard.notNullInvariant(raw, "raw");
        return delegate.encode(raw);
    }

    @Override
    public boolean matches(String raw, String hashed) {
        if (raw == null || hashed == null) return false;
        return delegate.matches(raw, hashed);
    }
}