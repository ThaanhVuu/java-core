package core.auth;

import java.util.UUID;

/**
 * Authenticated principal placed in {@code SecurityContextHolder} after JWT (+ optional DPoP and Redis whitelist) checks pass.
 */
public record AuthenticatedSession(
        UUID userId,
        UUID sessionId,
        String dpopJkt
) {}
