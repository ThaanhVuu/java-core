package core.common.exception;

/**
 * Mã lỗi sinh tự động từ {@code common-messages.properties}, {@code common-messages_vi.properties} bằng GenErrorKeys.java.
 * Không sửa tay: sửa file .properties rồi chạy lại script.
 */
public final class CommonError {

    private CommonError() {}

    /** Internal server error */
    public static ErrorDetail commonInternalError() {
        return new ErrorDetail("common.internal_error");
    }

    /** Internal server error: %s */
    public static ErrorDetail commonInternalErrorDetail(Object arg1) {
        return new ErrorDetail("common.internal_error_detail", arg1);
    }

    /** Invalid input */
    public static ErrorDetail commonBadRequest() {
        return new ErrorDetail("common.bad_request");
    }

    /** Invalid input: %s */
    public static ErrorDetail commonBadRequestDetail(Object arg1) {
        return new ErrorDetail("common.bad_request_detail", arg1);
    }

    /** Authentication required */
    public static ErrorDetail commonUnauthorized() {
        return new ErrorDetail("common.unauthorized");
    }

    /** Authentication required: %s */
    public static ErrorDetail commonUnauthorizedDetail(Object arg1) {
        return new ErrorDetail("common.unauthorized_detail", arg1);
    }

    /** Access denied */
    public static ErrorDetail commonForbidden() {
        return new ErrorDetail("common.forbidden");
    }

    /** Access denied: %s */
    public static ErrorDetail commonForbiddenDetail(Object arg1) {
        return new ErrorDetail("common.forbidden_detail", arg1);
    }

    /** Resource not found */
    public static ErrorDetail commonNotFound() {
        return new ErrorDetail("common.not_found");
    }

    /** Resource not found: %s */
    public static ErrorDetail commonNotFoundDetail(Object arg1) {
        return new ErrorDetail("common.not_found_detail", arg1);
    }

    /** Resource already exists */
    public static ErrorDetail commonConflict() {
        return new ErrorDetail("common.conflict");
    }

    /** Resource already exists: %s */
    public static ErrorDetail commonConflictDetail(Object arg1) {
        return new ErrorDetail("common.conflict_detail", arg1);
    }

    /** Validation failed */
    public static ErrorDetail commonValidationFailed() {
        return new ErrorDetail("common.validation_failed");
    }

    /** Method not allowed */
    public static ErrorDetail commonMethodNotAllowed() {
        return new ErrorDetail("common.method_not_allowed");
    }

    /** Unsupported media type */
    public static ErrorDetail commonUnsupportedMediaType() {
        return new ErrorDetail("common.unsupported_media_type");
    }

    /** Too many requests */
    public static ErrorDetail commonTooManyRequests() {
        return new ErrorDetail("common.too_many_requests");
    }

    /** Too many requests: %s */
    public static ErrorDetail commonTooManyRequestsDetail(Object arg1) {
        return new ErrorDetail("common.too_many_requests_detail", arg1);
    }

    /** Service temporarily unavailable */
    public static ErrorDetail commonServiceUnavailable() {
        return new ErrorDetail("common.service_unavailable");
    }

    /** Service temporarily unavailable: %s */
    public static ErrorDetail commonServiceUnavailableDetail(Object arg1) {
        return new ErrorDetail("common.service_unavailable_detail", arg1);
    }

    /** Upstream service timed out */
    public static ErrorDetail commonGatewayTimeout() {
        return new ErrorDetail("common.gateway_timeout");
    }

    /** Data was modified by someone else, please reload */
    public static ErrorDetail commonStaleData() {
        return new ErrorDetail("common.stale_data");
    }

    /** %s is required */
    public static ErrorDetail commonRequired(Object arg1) {
        return new ErrorDetail("common.required", arg1);
    }

    /** Filter not allowed: %s */
    public static ErrorDetail commonFilterNotAllowed(Object arg1) {
        return new ErrorDetail("common.filter_not_allowed", arg1);
    }

    /** Sort not allowed: %s */
    public static ErrorDetail commonSortNotAllowed(Object arg1) {
        return new ErrorDetail("common.sort_not_allowed", arg1);
    }

    /** Invalid value for filter: %s */
    public static ErrorDetail commonInvalidFilterValue(Object arg1) {
        return new ErrorDetail("common.invalid_filter_value", arg1);
    }

    /** Not install secret key for Cipher */
    public static ErrorDetail commonNotInstallSecretKey() {
        return new ErrorDetail("common.not_install_secret_key");
    }

    /** Key derivation failed */
    public static ErrorDetail commonKeyError() {
        return new ErrorDetail("common.key_error");
    }

    /** Encrypt failed */
    public static ErrorDetail commonEncryptFailed() {
        return new ErrorDetail("common.encrypt_failed");
    }

    /** Failed to sign HMAC */
    public static ErrorDetail commonHmacSignFailed() {
        return new ErrorDetail("common.hmac_sign_failed");
    }

    /** Invalid %s */
    public static ErrorDetail commonInvalidParam(Object arg1) {
        return new ErrorDetail("common.invalid_param", arg1);
    }

    /** Input too long, must be less than %s characters */
    public static ErrorDetail commonTooLong(Object arg1) {
        return new ErrorDetail("common.too_long", arg1);
    }

    /** Expiry time must not be before start time */
    public static ErrorDetail commonPeriodInvalid() {
        return new ErrorDetail("common.period_invalid");
    }

    /** Effective period must be within the allowed period. */
    public static ErrorDetail commonPeriodNotSubset() {
        return new ErrorDetail("common.period_not_subset");
    }
}
