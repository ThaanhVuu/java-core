package core.auth;

import com.nimbusds.jose.jwk.JWK;
import core.security.audit.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.DPoPProofContext;
import org.springframework.security.oauth2.jwt.DPoPProofJwtDecoderFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Verifies access JWT (via JWKS), optional DPoP proof ({@code cnf.jkt}), and optional Redis session whitelist.
 * Places {@link AuthenticatedUser} as the authentication principal so {@code ActorProvider} works automatically.
 */
public class JwtDpopVerificationFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(JwtDpopVerificationFilter.class);
    private static final String FIELD_USER_ID = "userId";
    private static final String FIELD_DPOP_JKT = "dpopJkt";
    private static final int MAX_DPOP_LENGTH = 8_192;

    private final JwtDecoder jwtDecoder;
    private final AuthResourceProperties properties;
    private final StringRedisTemplate redisTemplate;
    private final DPoPProofJwtDecoderFactory dpopDecoderFactory = new DPoPProofJwtDecoderFactory();

    public JwtDpopVerificationFilter(
            JwtDecoder jwtDecoder,
            AuthResourceProperties properties,
            StringRedisTemplate redisTemplate
    ) {
        this.jwtDecoder = jwtDecoder;
        this.properties = properties;
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || (!authHeader.startsWith("DPoP ") && !authHeader.startsWith("Bearer "))) {
            filterChain.doFilter(request, response);
            return;
        }

        String rawToken = authHeader.substring(authHeader.indexOf(' ') + 1).trim();
        if (rawToken.isEmpty()) {
            writeUnauthorized(response);
            return;
        }

        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(rawToken);
        } catch (JwtException e) {
            writeUnauthorized(response);
            return;
        }

        UUID userId;
        UUID sessionId;
        try {
            String sub = jwt.getSubject();
            String sid = jwt.getClaimAsString("sid");
            if (sub == null || sid == null) {
                writeUnauthorized(response);
                return;
            }
            userId = UUID.fromString(sub);
            sessionId = UUID.fromString(sid);
        } catch (IllegalArgumentException e) {
            writeUnauthorized(response);
            return;
        }

        String dpopJkt = null;
        if (properties.isDpopRequired()) {
            dpopJkt = verifyDpop(request, jwt);
            if (dpopJkt == null) {
                writeUnauthorized(response);
                return;
            }
        }

        if (properties.isCheckSessionWhitelist() && redisTemplate != null) {
            if (!isSessionActive(sessionId, userId, dpopJkt)) {
                writeUnauthorized(response);
                return;
            }
        }

        String username = jwt.getClaimAsString("username");
        Set<UUID> permissionGroupIds = readUuidSetClaim(jwt, "pgids");
        Collection<GrantedAuthority> authorities = readAuthoritiesClaim(jwt, "perms");

        AuthenticatedUser principal = new AuthenticatedUser(
                userId,
                username != null ? username : userId.toString(),
                permissionGroupIds,
                authorities
        );
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
        authentication.setDetails(new AuthenticatedSession(userId, sessionId, dpopJkt));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private Set<UUID> readUuidSetClaim(Jwt jwt, String claimName) {
        List<String> raw = jwt.getClaimAsStringList(claimName);
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        Set<UUID> ids = new HashSet<>();
        for (String value : raw) {
            try {
                ids.add(UUID.fromString(value));
            } catch (IllegalArgumentException ignored) {
                log.debug("Ignoring invalid UUID in claim {}: {}", claimName, value);
            }
        }
        return Set.copyOf(ids);
    }

    private Collection<GrantedAuthority> readAuthoritiesClaim(Jwt jwt, String claimName) {
        List<String> raw = jwt.getClaimAsStringList(claimName);
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
                .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                .toList();
    }

    @SuppressWarnings("unchecked")
    private String verifyDpop(HttpServletRequest request, Jwt accessJwt) {
        String proof = request.getHeader("DPoP");
        if (proof == null || proof.isBlank() || proof.length() > MAX_DPOP_LENGTH) {
            return null;
        }
        try {
            DPoPProofContext context = DPoPProofContext.withDPoPProof(proof)
                    .method(request.getMethod())
                    .targetUri(request.getRequestURL().toString())
                    .build();
            Jwt dpopJwt = dpopDecoderFactory.createDecoder(context).decode(proof);
            Object jwkHeader = dpopJwt.getHeaders().get("jwk");
            if (!(jwkHeader instanceof Map<?, ?>)) {
                return null;
            }
            JWK publicKey = JWK.parse((Map<String, Object>) jwkHeader);
            if (!"ES256".equals(String.valueOf(dpopJwt.getHeaders().get("alg"))) || publicKey.isPrivate()) {
                return null;
            }
            String thumbprint = publicKey.computeThumbprint().toString();
            Object cnf = accessJwt.getClaims().get("cnf");
            if (!(cnf instanceof Map<?, ?> cnfMap) || !thumbprint.equals(String.valueOf(cnfMap.get("jkt")))) {
                return null;
            }
            return thumbprint;
        } catch (Exception e) {
            log.debug("DPoP verification failed: {}", e.getMessage());
            return null;
        }
    }

    private boolean isSessionActive(UUID sessionId, UUID userId, String dpopJkt) {
        String sessionKey = properties.getSessionKeyPrefix() + sessionId;
        List<Object> values = redisTemplate.opsForHash()
                .multiGet(sessionKey, List.of(FIELD_USER_ID, FIELD_DPOP_JKT));
        if (values == null || values.size() != 2 || values.get(0) == null) {
            return false;
        }
        if (!userId.toString().equals(String.valueOf(values.get(0)))) {
            return false;
        }
        if (dpopJkt != null) {
            return values.get(1) != null && dpopJkt.equals(String.valueOf(values.get(1)));
        }
        return true;
    }

    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":\"auth.unauthorized\",\"message\":\"Unauthorized\"}");
    }
}
