package core.common.exception;

/**
 * Loại lỗi, độc lập với giao thức. Tầng web đổi sang HTTP status khi dựng response.
 *
 * <pre>{@code
 * throw AppException.notFound(CommonError.commonNotFound());   // kind() == NOT_FOUND
 * Guard.check(!exists, () -> AppException.conflict(IdentityMessage.nameExists(name)));
 * }</pre>
 */
public enum ErrorKind {
    BAD_REQUEST,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    TOO_MANY_REQUESTS,
    INTERNAL,
    UNAVAILABLE;

    /** {@return true nếu lỗi do phía server (cần log kèm stack trace)} */
    public boolean isServerError() {
        return this == INTERNAL || this == UNAVAILABLE;
    }
}
