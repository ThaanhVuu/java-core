package core.security.permission;

import java.util.List;

@FunctionalInterface
public interface PermissionRegistrar {
    void register(List<PermissionEntry> permissions);
}