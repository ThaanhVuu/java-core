package core.common.exception;

/**
 * Mã lỗi sinh tự động từ {@code common-messages.properties}, {@code common-messages_vi.properties} bằng gen_error_keys.py.
 * Không sửa tay: sửa file .properties rồi chạy lại script.
 */
public final class CommonError {

    private CommonError() {}

    /** Internal server error */
    public static ErrorDetail commonInternalError() {
        return new ErrorDetail("common.internal_error");
    }

    /** Invalid input */
    public static ErrorDetail commonBadRequest() {
        return new ErrorDetail("common.bad_request");
    }

    /** Authentication required */
    public static ErrorDetail commonUnauthorized() {
        return new ErrorDetail("common.unauthorized");
    }

    /** Access denied */
    public static ErrorDetail commonForbidden() {
        return new ErrorDetail("common.forbidden");
    }

    /** Resource not found */
    public static ErrorDetail commonNotFound() {
        return new ErrorDetail("common.not_found");
    }

    /** Resource already exists */
    public static ErrorDetail commonConflict() {
        return new ErrorDetail("common.conflict");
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

    /** Service temporarily unavailable */
    public static ErrorDetail commonServiceUnavailable() {
        return new ErrorDetail("common.service_unavailable");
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
}
