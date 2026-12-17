package core.common;

import core.common.exception.AppException;
import core.common.exception.CommonError;
import core.common.exception.ErrorDetail;

import java.time.Instant;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Kiểm tra điều kiện, ném {@link AppException} khi vi phạm. Message lấy từ file message qua
 * {@link ErrorDetail}, không viết tại nơi gọi.
 *
 * <ul>
 *   <li>Không truyền loại lỗi: 400.</li>
 *   <li>Truyền {@code Supplier} exception: ném đúng exception đó.</li>
 *   <li>Hậu tố {@code Invariant}: bug nội bộ, client chỉ thấy 500 chung chung; {@code name}
 *       chỉ vào log.</li>
 * </ul>
 *
 * <pre>{@code
 * this.id = Guard.notNullInvariant(id, "id");                                  // null -> 500
 * String name = Guard.notBlank(cmd.name(), CommonError.commonRequired("name")).strip();   // 400
 * String email = Guard.email(cmd.email());                                     // 400, đã strip + lower-case
 * Guard.check(period.contains(now), () -> AppException.conflict(IdentityMessage.groupOutOfValidity()));
 * }</pre>
 *
 * <p>Với bản nhận {@code ErrorDetail}, detail được tạo trước khi kiểm tra, kể cả khi điều kiện đúng;
 * chi phí chỉ là một object nhỏ. Bản nhận {@code Supplier} chỉ tạo exception khi vi phạm.
 */
public final class Guard {

    private static final int EMAIL_MAX_LENGTH = 255;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private Guard() {}

    // ---------------------------------------------------------------- email

    /**
     * Chuẩn hóa và kiểm tra email: strip, lower-case, tối đa 255 ký tự, đúng định dạng.
     *
     * @return email đã strip và lower-case
     * @throws AppException 400 {@code common.required("email")} nếu null hoặc blank;
     *         400 {@code common.validation_failed} nếu sai định dạng hoặc dài quá 255
     */
    public static String email(String value) {
        return email(value, "email");
    }

    /**
     * Như {@link #email(String)} nhưng chỉ định tên field dùng trong lỗi {@code required}.
     *
     * @return email đã strip và lower-case
     * @throws AppException 400 nếu null, blank, sai định dạng hoặc dài quá 255
     */
    public static String email(String value, String fieldName) {
        notBlank(value, CommonError.commonRequired(fieldName));
        String v = value.strip().toLowerCase(Locale.ROOT);
        if (v.length() > EMAIL_MAX_LENGTH || !EMAIL_PATTERN.matcher(v).matches()) {
            throw AppException.badRequest(CommonError.commonValidationFailed());
        }
        return v;
    }

    // ---------------------------------------------------------------- 400

    /** {@return {@code value}} @throws AppException 400 {@code error} nếu {@code value} là null */
    public static <T> T notNull(T value, ErrorDetail error) {
        return notNull(value, () -> AppException.badRequest(error));
    }

    /** {@return {@code value}, không trim} @throws AppException 400 {@code error} nếu null hoặc blank */
    public static String notBlank(String value, ErrorDetail error) {
        return notBlank(value, () -> AppException.badRequest(error));
    }

    /** {@return {@code value}} @throws AppException 400 {@code error} nếu null hoặc không trước thời điểm hiện tại */
    public static Instant beforeNow(Instant value, ErrorDetail error) {
        return beforeNow(value, () -> AppException.badRequest(error));
    }

    /** {@return {@code value}} @throws AppException 400 {@code error} nếu null hoặc không sau thời điểm hiện tại */
    public static Instant afterNow(Instant value, ErrorDetail error) {
        return afterNow(value, () -> AppException.badRequest(error));
    }

    /** @throws AppException 400 {@code error} nếu {@code condition} sai */
    public static void check(boolean condition, ErrorDetail error) {
        check(condition, () -> AppException.badRequest(error));
    }

    // ---------------------------------------------------------------- exception tùy chọn

    /** {@return {@code value}} @throws AppException {@code error} nếu null */
    public static <T> T notNull(T value, Supplier<AppException> error) {
        if (value == null) throw error.get();
        return value;
    }

    /** {@return {@code value}, không trim} @throws AppException {@code error} nếu null hoặc blank */
    public static String notBlank(String value, Supplier<AppException> error) {
        if (value == null || value.isBlank()) throw error.get();
        return value;
    }

    /** {@return {@code value}} @throws AppException {@code error} nếu null hoặc không trước now (so sánh chặt) */
    public static Instant beforeNow(Instant value, Supplier<AppException> error) {
        if (value == null || !value.isBefore(Instant.now())) throw error.get();
        return value;
    }

    /** {@return {@code value}} @throws AppException {@code error} nếu null hoặc không sau now (so sánh chặt) */
    public static Instant afterNow(Instant value, Supplier<AppException> error) {
        if (value == null || !value.isAfter(Instant.now())) throw error.get();
        return value;
    }

    /** @throws AppException {@code error} nếu {@code condition} sai */
    public static void check(boolean condition, Supplier<AppException> error) {
        if (!condition) throw error.get();
    }

    // ---------------------------------------------------------------- invariant

    /**
     * Kiểm tra điều kiện mà code tự đảm bảo đúng; sai nghĩa là bug.
     *
     * <pre>{@code
     * Guard.checkInvariant(!ancestorIds.contains(id), "group cannot be its own ancestor");
     * }</pre>
     *
     * @param message mô tả điều kiện bị vi phạm, chỉ ghi vào log qua cause, không trả về client
     * @throws AppException 500 {@code common.internal_error} nếu {@code condition} sai
     */
    public static void checkInvariant(boolean condition, String message) {
        if (!condition) {
            throw AppException.internal(CommonError.commonInternalError(),
                    new IllegalStateException(message));
        }
    }

    /**
     * Kiểm tra giá trị mà code tự đảm bảo khác null; null nghĩa là bug.
     *
     * @param name tên giá trị, chỉ ghi vào log qua cause, không trả về client
     * @return {@code value}
     * @throws AppException 500 {@code common.internal_error} nếu {@code value} là null
     */
    public static <T> T notNullInvariant(T value, String name) {
        if (value == null) {
            throw AppException.internal(CommonError.commonInternalError(),
                    new IllegalStateException(name + " must not be null"));
        }
        return value;
    }
}