package core.common;

import java.io.Serializable;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record Actor(
        UUID userId,
        String username,
        Set<UUID> permissionGroupIds
) implements Serializable {
    public static final Actor SYSTEM = new Actor(null, "SYSTEM", Set.of());
    public static final Actor ANONYMOUS = new Actor(null, "ANONYMOUS", Set.of());

    public Actor {
        permissionGroupIds = permissionGroupIds == null ? Set.of() : Set.copyOf(permissionGroupIds);
    }
}