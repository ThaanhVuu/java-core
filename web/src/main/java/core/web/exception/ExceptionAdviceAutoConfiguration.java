package core.web.exception;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Đăng ký các advice phụ thuộc thư viện tùy chọn. Mỗi advice nằm trong một cấu hình riêng có
 * {@code @ConditionalOnClass}: service không có thư viện thì class advice không bao giờ được
 * nạp, nên không lỗi {@code NoClassDefFoundError} lúc khởi động. Advice cho Spring Security nằm
 * ở module security.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ExceptionAdviceAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.orm.ObjectOptimisticLockingFailureException")
    static class Persistence {
        @Bean
        PersistenceExceptionAdvice persistenceExceptionAdvice() {
            return new PersistenceExceptionAdvice();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "jakarta.validation.ConstraintViolationException")
    static class Validation {
        @Bean
        ConstraintViolationAdvice constraintViolationAdvice() {
            return new ConstraintViolationAdvice();
        }
    }
}