package core.security.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = {
        "org.springframework.security.core.context.SecurityContextHolder",
        "core.web.exception.ErrorResponses"
})
public class SecurityExceptionAutoConfiguration {

    @Bean
    SecurityExceptionAdvice securityExceptionAdvice() {
        return new SecurityExceptionAdvice();
    }
}