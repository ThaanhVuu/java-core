package core.security.audit;

import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String username,
        Set<UUID> permissionGroupIds,
        Collection<? extends GrantedAuthority> authorities
) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return userId.toString();
    }
}
