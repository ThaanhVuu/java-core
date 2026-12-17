package core.common.exception;

/**
 * Một dòng lỗi: key trong file message và tham số điền vào placeholder ({@code %s}, {@code %d}...).
 *
 * <p>Không tạo trực tiếp: dùng method của class sinh từ file message ({@link CommonError}, lớp
 * lỗi của từng service), method đó có đúng số tham số của message nên truyền sai thì lỗi biên
 * dịch.
 *
 * <pre>{@code
 * CommonError.commonNotFound()                         // common.not_found
 * IdentityError.permissionGroupNameExists(name)        // permission_group.name_exists, 1 tham số
 * }</pre>
 *
 * @param key  key trong file {@code .properties}
 * @param args tham số điền vào message
 */
public record ErrorDetail(String key, Object... args) {

    public ErrorDetail {
        args = args == null ? new Object[0] : args.clone();
    }

    @Override
    public Object[] args() {
        return args.clone();
    }

    /**
     * Dạng để ghi log và debug: {@code key} hoặc {@code key[arg1, arg2]}. Mặc định của record in mảng
     * {@code args} thành {@code [Ljava.lang.Object;@6dcda70e}. Đây KHÔNG phải message đã dịch; muốn
     * chữ theo ngôn ngữ của request thì dùng {@code core.web.i18n.Messages}.
     */
    @Override
    public String toString() {
        return args.length == 0 ? key : key + java.util.Arrays.toString(args);
    }
}