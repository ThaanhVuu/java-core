package core.common.exception;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Exception nghiệp vụ duy nhất cho mọi tầng; độc lập với HTTP bằng {@link ErrorKind}.
 * Các factory theo loại lỗi nhận chuỗi bổ sung cho thông báo mặc định hoặc {@link ErrorDetail}
 * chứa mã lỗi và tham số. Tầng web chọn bản dịch theo {@code Accept-Language}.
 *
 * <pre>{@code
 * throw AppException.notFound();
 * throw AppException.conflict(groupName);
 * throw AppException.badRequest(PermissionError.permissionDescriptionInvalid(255));
 * throw AppException.badRequest(errors);
 *
 * // dùng với Optional.orElseThrow
 * var saved = groupRepository.findById(id).orElseThrow(AppException::notFound);
 *
 * // kèm nguyên nhân gốc (chỉ ghi log stack trace, không trả về client)
 * throw AppException.internal(CommonError.commonEncryptFailed(), e);
 * throw AppException.internal(e);
 * throw AppException.of(ErrorKind.BAD_REQUEST, CommonError.commonInvalidParam("device Id"), e);
 * }</pre>
 *
 * <p>{@link #getMessage()} chỉ gồm key và tham số, không dịch, dùng cho log.
 */
public final class AppException extends RuntimeException {

    private final ErrorKind kind;
    private final List<ErrorDetail> details;

    private AppException(ErrorKind kind, List<ErrorDetail> details, Throwable cause) {
        super(describe(Objects.requireNonNull(details, "details")), cause);
        this.kind = Objects.requireNonNull(kind, "kind");
        if (details.isEmpty()) {
            throw new IllegalArgumentException("details must not be empty");
        }
        this.details = List.copyOf(details);
    }

    public static AppException of(ErrorKind kind, ErrorDetail detail) {
        return new AppException(kind, List.of(Objects.requireNonNull(detail, "detail")), null);
    }

    public static AppException of(ErrorKind kind, ErrorDetail detail, Throwable cause) {
        return new AppException(kind, List.of(Objects.requireNonNull(detail, "detail")), cause);
    }

    public static AppException of(ErrorKind kind, List<ErrorDetail> details) {
        return new AppException(kind, details, null);
    }

    public static AppException of(ErrorKind kind, List<ErrorDetail> details, Throwable cause) {
        return new AppException(kind, details, cause);
    }

    // ---------------------------------------------------------------- shortcuts

    public static AppException badRequest() {
        return badRequest(CommonError.commonBadRequest());
    }

    public static AppException badRequest(String detail) {
        return hasText(detail) ? badRequest(CommonError.commonBadRequestDetail(detail)) : badRequest();
    }

    public static AppException badRequest(Throwable cause) {
        return badRequest(CommonError.commonBadRequest(), cause);
    }

    public static AppException badRequest(ErrorDetail detail) {
        return of(ErrorKind.BAD_REQUEST, detail);
    }

    public static AppException badRequest(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.BAD_REQUEST, detail, cause);
    }

    public static AppException badRequest(List<ErrorDetail> details) {
        return of(ErrorKind.BAD_REQUEST, details);
    }

    public static AppException badRequest(List<ErrorDetail> details, Throwable cause) {
        return of(ErrorKind.BAD_REQUEST, details, cause);
    }

    public static AppException unauthorized() {
        return unauthorized(CommonError.commonUnauthorized());
    }

    public static AppException unauthorized(String detail) {
        return hasText(detail) ? unauthorized(CommonError.commonUnauthorizedDetail(detail)) : unauthorized();
    }

    public static AppException unauthorized(Throwable cause) {
        return unauthorized(CommonError.commonUnauthorized(), cause);
    }

    public static AppException unauthorized(ErrorDetail detail) {
        return of(ErrorKind.UNAUTHORIZED, detail);
    }

    public static AppException unauthorized(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.UNAUTHORIZED, detail, cause);
    }

    public static AppException forbidden() {
        return forbidden(CommonError.commonForbidden());
    }

    public static AppException forbidden(String detail) {
        return hasText(detail) ? forbidden(CommonError.commonForbiddenDetail(detail)) : forbidden();
    }

    public static AppException forbidden(Throwable cause) {
        return forbidden(CommonError.commonForbidden(), cause);
    }

    public static AppException forbidden(ErrorDetail detail) {
        return of(ErrorKind.FORBIDDEN, detail);
    }

    public static AppException forbidden(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.FORBIDDEN, detail, cause);
    }

    public static AppException notFound() {
        return notFound(CommonError.commonNotFound());
    }

    public static AppException notFound(Object resource) {
        if (resource == null || (resource instanceof CharSequence s && s.toString().isBlank())) {
            return notFound();
        }
        return notFound(CommonError.commonNotFoundDetail(resource));
    }

    public static AppException notFound(Throwable cause) {
        return notFound(CommonError.commonNotFound(), cause);
    }

    public static AppException notFound(ErrorDetail detail) {
        return of(ErrorKind.NOT_FOUND, detail);
    }

    public static AppException notFound(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.NOT_FOUND, detail, cause);
    }

    public static AppException conflict() {
        return conflict(CommonError.commonConflict());
    }

    public static AppException conflict(String resource) {
        return hasText(resource) ? conflict(CommonError.commonConflictDetail(resource)) : conflict();
    }

    public static AppException conflict(Throwable cause) {
        return conflict(CommonError.commonConflict(), cause);
    }

    public static AppException conflict(ErrorDetail detail) {
        return of(ErrorKind.CONFLICT, detail);
    }

    public static AppException conflict(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.CONFLICT, detail, cause);
    }

    public static AppException tooManyRequests() {
        return tooManyRequests(CommonError.commonTooManyRequests());
    }

    public static AppException tooManyRequests(String detail) {
        return hasText(detail) ? tooManyRequests(CommonError.commonTooManyRequestsDetail(detail)) : tooManyRequests();
    }

    public static AppException tooManyRequests(Throwable cause) {
        return tooManyRequests(CommonError.commonTooManyRequests(), cause);
    }

    public static AppException tooManyRequests(ErrorDetail detail) {
        return of(ErrorKind.TOO_MANY_REQUESTS, detail);
    }

    public static AppException tooManyRequests(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.TOO_MANY_REQUESTS, detail, cause);
    }

    public static AppException internal() {
        return internal(CommonError.commonInternalError());
    }

    public static AppException internal(String detail) {
        return hasText(detail) ? internal(CommonError.commonInternalErrorDetail(detail)) : internal();
    }

    public static AppException internal(Throwable cause) {
        return internal(CommonError.commonInternalError(), cause);
    }

    public static AppException internal(ErrorDetail detail) {
        return of(ErrorKind.INTERNAL, detail);
    }

    public static AppException internal(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.INTERNAL, detail, cause);
    }

    public static AppException unavailable() {
        return unavailable(CommonError.commonServiceUnavailable());
    }

    public static AppException unavailable(String detail) {
        return hasText(detail) ? unavailable(CommonError.commonServiceUnavailableDetail(detail)) : unavailable();
    }

    public static AppException unavailable(Throwable cause) {
        return unavailable(CommonError.commonServiceUnavailable(), cause);
    }

    public static AppException unavailable(ErrorDetail detail) {
        return of(ErrorKind.UNAVAILABLE, detail);
    }

    public static AppException unavailable(ErrorDetail detail, Throwable cause) {
        return of(ErrorKind.UNAVAILABLE, detail, cause);
    }

    /** {@return loại lỗi, tầng web đổi sang HTTP status} */
    public ErrorKind kind() {
        return kind;
    }

    /** {@return danh sách lỗi chưa dịch, luôn có ít nhất 1 phần tử} */
    public List<ErrorDetail> details() {
        return details;
    }

    private static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private static String describe(List<ErrorDetail> details) {
        return details.stream()
                .map(d -> d.args().length == 0 ? d.key() : d.key() + Arrays.toString(d.args()))
                .collect(Collectors.joining("; "));
    }
}
