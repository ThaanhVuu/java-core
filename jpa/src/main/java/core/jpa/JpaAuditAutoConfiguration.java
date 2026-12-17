package core.jpa;

import core.common.Auditors;
import core.jpa.ddd.AuditableAggregateRoot;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Bật Spring Data JPA Auditing cho mọi service dùng thư viện.
 *
 * <p>Chỉ kích hoạt khi classpath có Spring Data JPA; không cần Spring Security. Service không
 * cần cấu hình gì thêm: entity kế thừa {@link AuditableAggregateRoot} là đủ.
 *
 * <p>Người thao tác lấy từ bean {@link AuditorAware}:
 * <ul>
 *   <li>Service có module security: bean của module đó, ghi {@code Authentication.getName()}
 *       (email) của người đang đăng nhập.</li>
 *   <li>Không có bean nào khác: mặc định luôn là {@link Auditors#SYSTEM}.</li>
 * </ul>
 *
 * <p>Id người dùng (cột {@code created_by_id}/{@code updated_by_id}) lấy từ bean
 * {@link core.common.AuditorIdProvider}; không có bean thì để {@code NULL}.
 *
 * <p>Thời gian lấy từ bean {@link Clock} (module boot, {@code core.boot.ClockAutoConfiguration});
 * không có bean nào thì dùng đồng hồ hệ thống UTC.
 *
 * <p>Service muốn đổi cách lấy người thao tác chỉ cần khai bean {@link AuditorAware} riêng:
 *
 * <pre>{@code
 * @Configuration
 * class AuditConfig {
 *     // Ghi user id thay vì email
 *     @Bean
 *     AuditorAware<String> auditorAware() {
 *         return () -> Optional.of(CurrentUser.id().orElse(Auditors.SYSTEM));
 *     }
 * }
 * }</pre>
 *
 * <p>Tương tự, khai bean {@link DateTimeProvider} tên {@code auditDateTimeProvider} để đổi nguồn
 * thời gian riêng cho audit; còn muốn cố định thời gian trong test thì thay bean {@link Clock}.
 */
@AutoConfiguration(afterName = "core.boot.ClockAutoConfiguration")
@ConditionalOnClass(AuditingEntityListener.class)
@EnableJpaAuditing(dateTimeProviderRef = "auditDateTimeProvider")
public class JpaAuditAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(AuditorAware.class)
    AuditorAware<String> auditorAware() {
        return () -> Optional.of(Auditors.SYSTEM);
    }

    @Bean
    @ConditionalOnMissingBean(name = "auditDateTimeProvider")
    DateTimeProvider auditDateTimeProvider(ObjectProvider<Clock> clock) {
        return () -> Optional.of(Instant.now(clock.getIfAvailable(Clock::systemUTC)));
    }
}