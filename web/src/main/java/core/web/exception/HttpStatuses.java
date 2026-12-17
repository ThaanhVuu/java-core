package core.web.exception;

import core.common.exception.ErrorKind;
import org.springframework.http.HttpStatus;

/**
 * Đổi {@link ErrorKind} (không phụ thuộc giao thức) sang HTTP status.
 *
 * <pre>{@code
 * HttpStatus status = HttpStatuses.of(ex.kind());   // ErrorKind.NOT_FOUND -> 404
 * }</pre>
 */
public final class HttpStatuses {

    private HttpStatuses() {}

    /** {@return HTTP status tương ứng với {@code kind}} */
    public static HttpStatus of(ErrorKind kind) {
        // không có default: thêm ErrorKind mới mà quên map thì compiler báo lỗi
        return switch (kind) {
            case BAD_REQUEST -> HttpStatus.BAD_REQUEST;
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case TOO_MANY_REQUESTS -> HttpStatus.TOO_MANY_REQUESTS;
            case INTERNAL -> HttpStatus.INTERNAL_SERVER_ERROR;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }
}
