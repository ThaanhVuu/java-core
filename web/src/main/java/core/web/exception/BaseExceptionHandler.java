package core.web.exception;

import core.common.exception.AppException;
import core.common.exception.CommonError;
import core.common.exception.ErrorBody;
import core.common.exception.ErrorDetail;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceAware;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.List;
import java.util.Locale;

/**
 * Lớp cơ sở xử lý exception; mọi lỗi trả về dạng {@link ErrorBody}.
 *
 * <pre>{@code
 * @RestControllerAdvice
 * public class GlobalExceptionHandler extends BaseExceptionHandler {}
 * }</pre>
 *
 * <p>Message dịch theo header {@code Accept-Language}. Service khai trong application.properties:
 * <pre>
 * spring.messages.basename=messages,messages/common-messages
 * spring.messages.fallback-to-system-locale=false
 * </pre>
 *
 * <p>Lỗi của Spring Security và {@code ConstraintViolationException} do
 * {@code SecurityExceptionAdvice} (module security) và {@link ConstraintViolationAdvice} xử lý (tự bật khi service
 * có thư viện tương ứng), không nằm ở đây.
 */
public abstract class BaseExceptionHandler implements MessageSourceAware {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    private MessageSource messageSource;

    @Override
    public void setMessageSource(@NonNull MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    // ---------------------------------------------------------------- handlers

    /**
     * Lỗi nghiệp vụ do code tự ném.
     * 5xx luôn log error kèm stack trace; 4xx có {@code cause} log warn kèm stack trace để
     * điều tra nguyên nhân gốc, không có {@code cause} chỉ log warn một dòng.
     */
    @ExceptionHandler(AppException.class)
    public ResponseEntity<ErrorBody> handleApp(AppException ex) {
        HttpStatus status = HttpStatuses.of(ex.kind());
        if (ex.kind().isServerError()) {
            log.error("AppException {} ({}): {}", status.value(), ex.kind(), ex.getMessage(), ex);
        } else if (ex.getCause() != null) {
            log.warn("AppException {} ({}): {}", status.value(), ex.kind(), ex.getMessage(), ex);
        } else {
            log.warn("AppException {} ({}): {}", status.value(), ex.kind(), ex.getMessage());
        }
        List<ErrorBody.ErrorItem> items = ex.details().stream()
                .map(d -> new ErrorBody.ErrorItem(d.key(), localize(d)))
                .toList();
        return build(items, status);
    }

    /** Lỗi {@code @Valid}: lỗi của field ra dạng "field: message", lỗi mức class ra "message". */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorBody> handleValidation(MethodArgumentNotValidException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String code = CommonError.commonValidationFailed().key();
        List<ErrorBody.ErrorItem> items = ex.getBindingResult().getAllErrors().stream()
                .map(e -> {
                    String message = messageSource == null ? e.getDefaultMessage()
                            : messageSource.getMessage(e, locale);
                    String text = e instanceof FieldError fe ? fe.getField() + ": " + message : message;
                    return new ErrorBody.ErrorItem(code, text);
                })
                .toList();
        return build(items, HttpStatus.BAD_REQUEST);
    }

    /** JSON sai cú pháp hoặc sai kiểu; chi tiết không trả về client. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorBody> handleUnreadable(HttpMessageNotReadableException ex) {
        return build(CommonError.commonBadRequest(), HttpStatus.BAD_REQUEST);
    }

    /** Thiếu header bắt buộc ({@code @RequestHeader}); message nêu tên header. */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorBody> handleMissingHeader(MissingRequestHeaderException ex) {
        return build(CommonError.commonRequired(ex.getHeaderName()), HttpStatus.BAD_REQUEST);
    }

    /** Tham số trên URL sai kiểu, ví dụ {@code /groups/abc} khi cần UUID. */
    @ExceptionHandler(TypeMismatchException.class)
    public ResponseEntity<ErrorBody> handleTypeMismatch(TypeMismatchException ex) {
        return build(CommonError.commonBadRequest(), HttpStatus.BAD_REQUEST);
    }

    /** Lưới cuối: exception của Spring (404, 405, 415...) theo status của nó, còn lại là 500. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> handleOther(Exception ex) {
        if (ex instanceof ErrorResponse springError) {
            HttpStatus status = HttpStatus.resolve(springError.getStatusCode().value());
            if (status == null) {
                status = HttpStatus.INTERNAL_SERVER_ERROR;
            }
            if (status.is5xxServerError()) {
                log.error("Spring exception {}", status.value(), ex);
            }
            return build(fromStatus(status), status);
        }
        log.error("Unhandled exception", ex);
        return build(CommonError.commonInternalError(), HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // ---------------------------------------------------------------- helpers

    /** Dịch một dòng lỗi theo ngôn ngữ của request. */
    protected String localize(ErrorDetail detail) {
        return ErrorResponses.localize(messageSource, detail);
    }

    /** Response với một lỗi là bản dịch của {@code detail}. */
    protected ResponseEntity<ErrorBody> build(ErrorDetail detail, HttpStatus status) {
        return build(List.of(new ErrorBody.ErrorItem(detail.key(), localize(detail))), status);
    }

    /** Response với danh sách lỗi đã dịch sẵn. Lớp con override để đổi định dạng body. */
    protected ResponseEntity<ErrorBody> build(List<ErrorBody.ErrorItem> errors, HttpStatus status) {
        return ErrorResponses.build(errors, status);
    }

    /** Mã lỗi cho exception của Spring, theo HTTP status. */
    protected ErrorDetail fromStatus(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> CommonError.commonBadRequest();
            case UNAUTHORIZED -> CommonError.commonUnauthorized();
            case FORBIDDEN -> CommonError.commonForbidden();
            case NOT_FOUND -> CommonError.commonNotFound();
            case METHOD_NOT_ALLOWED -> CommonError.commonMethodNotAllowed();
            case CONFLICT -> CommonError.commonConflict();
            case UNSUPPORTED_MEDIA_TYPE -> CommonError.commonUnsupportedMediaType();
            case TOO_MANY_REQUESTS -> CommonError.commonTooManyRequests();
            case SERVICE_UNAVAILABLE -> CommonError.commonServiceUnavailable();
            case GATEWAY_TIMEOUT -> CommonError.commonGatewayTimeout();
            default -> status.is4xxClientError()
                    ? CommonError.commonBadRequest() : CommonError.commonInternalError();
        };
    }
}