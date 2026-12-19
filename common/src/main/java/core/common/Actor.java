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
    public static final Actor SYSTEM = new Actor(null, "SYSTEM", List.of());
    public static final Actor ANONYMOUS = new Actor(null, "ANONYMOUS", List.of());

    public Actor {
        permissionGroupIds = permissionGroupIds == null ? List.of() : List.copyOf(permissionGroupIds);
    }
}