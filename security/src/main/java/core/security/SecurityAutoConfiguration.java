package core.security;

import core.common.Auditors;
import core.security.audit.AuthenticatedUser;
import core.security.cryptographic.encoder.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Tự động cấu hình xử lý ngoại lệ bảo mật và JPA Auditing cho các microservice.
 * <ul>
 *   <li>Chuẩn hoá lỗi 401/403 theo định dạng lỗi của core:web.</li>
 *   <li>Cung cấp {@link AuditorAware} lưu email người thao tác vào created_by_user/updated_by_user,
 *       kèm id người dùng qua {@link core.common.AuditorIdProvider}.</li>
 * </ul>
 */
@AutoConfiguration(beforeName = "core.jpa.JpaAuditAutoConfiguration")
@ConditionalOnClass(name = "org.springframework.security.core.context.SecurityContextHolder")
public class SecurityAutoConfiguration {

    /**
     * Cấu hình xử lý ngoại lệ bảo mật (401/403) chuẩn hoá theo định dạng lỗi của core:web.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(name = "core.web.exception.ErrorResponses")
    static class Advice {
        @Bean
        SecurityExceptionAdvice securityExceptionAdvice() {
            return new SecurityExceptionAdvice();
        }
    }

    /**
     * Cấu hình JPA AuditorAware tự động điền thông tin người tạo/cập nhật bản ghi.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.data.domain.AuditorAware")
    static class Auditor {
        @Bean
        @ConditionalOnMissingBean(AuditorAware.class)
        AuditorAware<String> auditorAware() {
            return () -> Optional.of(resolveAuditor(SecurityContextHolder.getContext().getAuthentication()));
        }

        @Bean
        @ConditionalOnMissingBean(core.common.AuditorIdProvider.class)
        core.common.AuditorIdProvider auditorIdProvider() {
            return () -> {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                return auth != null && auth.getPrincipal() instanceof AuthenticatedUser user
                        ? Optional.of(user.userId()) : Optional.empty();
            };
        }

        private static String resolveAuditor(Authentication auth) {
            if (auth == null || !auth.isAuthenticated()) {
                return Auditors.SYSTEM;        // Chạy ngầm: job, Kafka consumer, scheduler
            }
            if (auth instanceof AnonymousAuthenticationToken) {
                return Auditors.ANONYMOUS;     // Request công khai chưa đăng nhập
            }
            if (auth.getPrincipal() instanceof AuthenticatedUser user) {
                return user.email();           // email người dùng; id nằm ở AuditorIdProvider
            }
            return auth.getName();
        }

        @Configuration(proxyBeanMethods = false)
        static class Encoders {

            @Bean(HasherNames.BYCRYPT)
            @Primary // mặc định nếu inject không chỉ định Qualifier
            @ConditionalOnMissingBean(name = HasherNames.BYCRYPT)
            Encoder bcryptEncoder() {
                return new BcryptEncoder();
            }

            @Bean(HasherNames.SHA256)
            @ConditionalOnMissingBean(name = HasherNames.SHA256)
            Encoder sha256Encoder() {
                return new Sha256Encoder();
            }

            @Bean(HasherNames.HMAC)
            @ConditionalOnMissingBean(name = HasherNames.HMAC)
            @ConditionalOnProperty(prefix = "core.security.hmac", name = "secret-key")
            Encoder hmacEncoder(@Value("${core.security.hmac.secret-key}") String secretKey) {
                return new HmacEncoder(secretKey);
            }
        }
    }
}