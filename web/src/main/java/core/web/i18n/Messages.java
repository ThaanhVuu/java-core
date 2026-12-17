package core.web.i18n;

import core.common.exception.ErrorDetail;
import core.web.exception.ErrorResponses;
import org.springframework.context.MessageSource;

/**
 * Dịch {@link ErrorDetail} thành chữ theo ngôn ngữ của request ({@code Accept-Language}), để service
 * khỏi phải tự giữ {@link MessageSource} và gọi {@link ErrorResponses#localize}.
 *
 * <pre>{@code
 * private final Messages messages;
 *
 * String title = messages.get(IdentityMessage.authMailUnknownDeviceTitle());
 * }</pre>
 *
 * <p>Key không có trong file message thì trả về chính key; tham số điền theo {@code %s}, {@code %d}.
 * Ngoài request (job, thread riêng) thì dùng locale mặc định của JVM.
 */
public class Messages {
    private final MessageSource messageSource;

    public Messages(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /**
     * @param detail dòng lỗi hoặc message cần dịch
     * @return chữ đã dịch theo locale hiện tại
     */
    public String get(ErrorDetail detail) {
        return ErrorResponses.localize(messageSource, detail);
    }
}
