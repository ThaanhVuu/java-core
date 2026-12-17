package core.common;

import java.util.Optional;
import java.util.UUID;

/**
 * Cho biết id người dùng đang thao tác, ghi vào cột {@code created_by_id}/{@code updated_by_id}
 * bên cạnh email trong {@code created_by_user}/{@code updated_by_user}.
 *
 * <p>Trả {@link Optional#empty()} khi không có người dùng cụ thể (job nền, request chưa đăng
 * nhập): hai cột id để {@code NULL}. Module security tự cung cấp bean này; service không dùng
 * security thì cột id luôn {@code NULL}.
 */
@FunctionalInterface
public interface AuditorIdProvider {

    /** {@return id người dùng đang đăng nhập, rỗng nếu không có} */
    Optional<UUID> currentUserId();
}
