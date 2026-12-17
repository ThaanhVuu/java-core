package core.web.i18n;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;

/** Đăng ký {@link Messages} cho service dùng module web. */
@AutoConfiguration
public class MessagesAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    Messages messages(MessageSource messageSource) {
        return new Messages(messageSource);
    }
}
