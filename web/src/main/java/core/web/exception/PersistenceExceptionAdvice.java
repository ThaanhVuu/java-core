package core.web.exception;

import core.common.exception.CommonError;
import core.common.exception.ErrorBody;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceAware;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Lỗi tầng persistence, đều trả 409:
 * <ul>
 *   <li>{@code ObjectOptimisticLockingFailureException}: hai transaction cùng sửa một dòng
 *       (xem {@code AuditableAggregateRoot#getVersion()} trong module jpa). Client tải lại dữ
 *       liệu rồi thử lại.</li>
 *   <li>{@code DataIntegrityViolationException}: vi phạm unique, khóa ngoại, not null... Chi
 *       tiết của database chỉ vào log, không trả về client.</li>
 * </ul>
 *
 * <p>Tự đăng ký qua {@link ExceptionAdviceAutoConfiguration} khi service có spring-orm, nên
 * {@code GlobalExceptionHandler extends BaseExceptionHandler} không cần làm gì thêm:
 *
 * <pre>{@code
 * @RestControllerAdvice
 * public class GlobalExceptionHandler extends BaseExceptionHandler {}
 * }</pre>
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PersistenceExceptionAdvice implements MessageSourceAware {

    private static final Logger log = LoggerFactory.getLogger(PersistenceExceptionAdvice.class);

    private MessageSource messageSource;

    @Override
    public void setMessageSource(@NonNull MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorBody> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        log.warn("Optimistic lock conflict", ex);
        return ErrorResponses.build(messageSource, CommonError.commonStaleData(), HttpStatus.CONFLICT);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorBody> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return ErrorResponses.build(messageSource, CommonError.commonConflict(), HttpStatus.CONFLICT);
    }
}
