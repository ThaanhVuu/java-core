package core.web.exception;

import core.common.exception.CommonError;
import core.common.exception.ErrorBody;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * Lỗi validation ngoài request body, ví dụ class service gắn {@code @Validated}. Message đã được
 * Bean Validation dịch sẵn; mỗi lỗi một dòng "field: message".
 *
 * <p>Tự đăng ký qua {@link ExceptionAdviceAutoConfiguration} khi service có Bean Validation.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ConstraintViolationAdvice {

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorBody> handleConstraintViolation(ConstraintViolationException ex) {
        String code = CommonError.commonValidationFailed().key();
        List<ErrorBody.ErrorItem> items = ex.getConstraintViolations().stream()
                .map(ConstraintViolationAdvice::line)
                .sorted()
                .map(msg -> new ErrorBody.ErrorItem(code, msg))
                .toList();
        return ErrorResponses.build(items, HttpStatus.BAD_REQUEST);
    }

    private static String line(ConstraintViolation<?> violation) {
        String field = null;
        for (Path.Node node : violation.getPropertyPath()) {
            field = node.getName();
        }
        return field == null ? violation.getMessage() : field + ": " + violation.getMessage();
    }
}