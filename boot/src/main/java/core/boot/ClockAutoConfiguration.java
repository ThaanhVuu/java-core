package core.boot;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

/**
 * Cung cấp sẵn bean {@link Clock} cho mọi service dùng thư viện.
 *
 * <p>Code nghiệp vụ nên inject {@link Clock} thay vì gọi {@code Instant.now()} trực tiếp, để test
 * có thể cố định thời gian:
 *
 * <pre>{@code
 * @Service
 * public class OrderHandler {
 *     private final Clock clock;
 *
 *     public OrderHandler(Clock clock) { this.clock = clock; }
 *
 *     public void place(PlaceOrder cmd) {
 *         Instant now = clock.instant();
 *         ...
 *     }
 * }
 * }</pre>
 *
 * <p>Service (hoặc test) khai bean {@link Clock} riêng thì bean mặc định này không được tạo:
 *
 * <pre>{@code
 * @TestConfiguration
 * class FixedClockConfig {
 *     @Bean
 *     Clock clock() {
 *         return Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
 *     }
 * }
 * }</pre>
 */
@AutoConfiguration
public class ClockAutoConfiguration {

    /**
     * {@return đồng hồ hệ thống theo múi giờ UTC; chỉ được đăng ký khi service chưa có bean
     * {@link Clock} nào}
     */
    @Bean
    @ConditionalOnMissingBean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
