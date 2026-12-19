package core.security.config;

import core.common.exception.CommonError;
import core.common.exception.ErrorBody;
import core.web.exception.ErrorResponses;
import org.jspecify.annotations.NonNull;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceAware;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Lỗi của Spring Security ném từ controller hoặc service (ví dụ {@code @PreAuthorize} từ chối).
 * Thiếu advice này thì {@code BaseExceptionHandler#handleOther(Exception)} (module web) bắt trước và trả 500.
 *
 * <p>Tự đăng ký qua {@link SecurityExceptionAutoConfiguration} khi service có cả Spring Security và module web; xếp
 * trước mọi advice khác. Lỗi ở tầng filter (trước khi vào controller) không đi qua đây.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityExceptionAdvice implements MessageSourceAware {

    private MessageSource messageSource;

    @Override
    public void setMessageSource(@NonNull MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorBody> handleAccessDenied(AccessDeniedException ex) {
        return ErrorResponses.build(messageSource, CommonError.commonForbidden(), HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorBody> handleAuthentication(AuthenticationException ex) {
        return ErrorResponses.build(messageSource, CommonError.commonUnauthorized(), HttpStatus.UNAUTHORIZED);
    }
}