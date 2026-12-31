package core.outbox;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class OutboxAutoConfigurationTest {

    // TransactionTemplate giả nên lịch chạy nền không chạm tới cơ sở dữ liệu.
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withPropertyValues("app.outbox.cleanup-cron=-")
            .withBean(JdbcClient.class, () -> mock(JdbcClient.class))
            .withBean(TransactionTemplate.class, () -> mock(TransactionTemplate.class))
            .withBean(JsonMapper.class, () -> JsonMapper.builder().build());

    @Test
    void createsKafkaTransportAndRelayWithoutServiceConfig() {
        runner.withConfiguration(AutoConfigurations.of(OutboxAutoConfiguration.class, KafkaAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).getBean(OutboxTransport.class).isInstanceOf(KafkaOutboxTransport.class);
                    assertThat(context).hasSingleBean(OutboxRelay.class);
                });
    }
}
