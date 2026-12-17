package core.common;

/**
 * Giá trị đặt vào cột người tạo/người sửa khi không có người dùng cụ thể.
 *
 * <pre>{@code
 * String actor = auth == null ? Auditors.SYSTEM : auth.getName();
 * }</pre>
 */
public final class Auditors {

    private Auditors() {}

    /** Job, scheduler, bootstrap: không có người dùng nào đang thao tác. */
    public static final String SYSTEM = "SYSTEM";

    /** Request công khai, chưa đăng nhập. */
    public static final String ANONYMOUS = "ANONYMOUS";
}
