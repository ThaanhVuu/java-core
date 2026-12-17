package core.web.exception;

import core.common.exception.ErrorBody;
import core.common.exception.ErrorDetail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.IllegalFormatException;
import java.util.List;

/**
 * Dịch message và dựng response lỗi; dùng chung cho {@link BaseExceptionHandler} và các
 * advice khác trong package này.
 */
public final class ErrorResponses {

    private static final Logger log = LoggerFactory.getLogger(ErrorResponses.class);

    private ErrorResponses() {}

    /**
     * Dịch một dòng lỗi theo ngôn ngữ của request ({@code Accept-Language}) rồi điền tham số.
     *
     * <p>Key không có trong file message nào thì trả về chính key. Message không khớp tham số
     * (chỉ xảy ra khi file message bị sửa mà không chạy lại script) thì log lỗi và trả về
     * message chưa điền, không làm hỏng response.
     *
     * @param messageSource nguồn bản dịch; {@code null} thì trả về key
     * @param detail        dòng lỗi
     * @return message đã dịch
     */
    public static String localize(MessageSource messageSource, ErrorDetail detail) {
        String key = detail.key();
        String template = messageSource == null ? null
                : messageSource.getMessage(key, null, null, LocaleContextHolder.getLocale());
        if (template == null) {
            return key;
        }
        try {
            return template.formatted(detail.args());   // luôn format để %% thành %
        } catch (IllegalFormatException e) {
            log.error("Message '{}' không khớp tham số {}", key, Arrays.toString(detail.args()), e);
            return template;
        }
    }

    /** Response với danh sách lỗi đã dịch sẵn. */
    public static ResponseEntity<ErrorBody> build(List<ErrorBody.ErrorItem> errors, HttpStatus status) {
        return ResponseEntity.status(status).body(new ErrorBody(errors));
    }

    /** Response với một lỗi là bản dịch của {@code detail}. */
    public static ResponseEntity<ErrorBody> build(MessageSource messageSource, ErrorDetail detail, HttpStatus status) {
        return build(messageSource, List.of(detail), status);
    }

    /** Response với danh sách lỗi được dịch từ {@code details}. */
    public static ResponseEntity<ErrorBody> build(MessageSource messageSource, List<ErrorDetail> details, HttpStatus status) {
        List<ErrorBody.ErrorItem> items = details.stream()
                .map(d -> new ErrorBody.ErrorItem(d.key(), localize(messageSource, d)))
                .toList();
        return build(items, status);
    }
}