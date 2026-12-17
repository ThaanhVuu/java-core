package core.outbox;

import com.rabbitmq.stream.Environment;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;

@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(OutboxProperties.class)
public class OutboxAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    OutboxStore outboxStore(JdbcClient jdbc, OutboxProperties props) {
        return new OutboxStore(jdbc, props.getSchema());
    }

    @Bean
    @ConditionalOnMissingBean
    OutboxWriter outboxWriter(OutboxStore store, JsonMapper mapper, Clock clock) {
        return new OutboxWriter(store, mapper, clock);
    }

    @Bean
    @ConditionalOnBean(OutboxTransport.class)
    @ConditionalOnMissingBean
    OutboxRelay outboxRelay(
            OutboxStore store,
            OutboxTransport transport,
            TransactionTemplate tx,
            Clock clock,
            OutboxProperties props
    ) {
        return new OutboxRelay(store, transport, tx, clock, props);
    }

    @Bean
    @ConditionalOnMissingBean
    OutboxCleaner outboxCleaner(
            OutboxStore store,
            TransactionTemplate tx,
            Clock clock,
            OutboxProperties props
    ) {
        return new OutboxCleaner(store, tx, clock, props);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Environment.class)
    static class RabbitMqTransportConfig {
        @Bean
        @ConditionalOnBean(Environment.class)
        @ConditionalOnMissingBean(OutboxTransport.class)
        OutboxTransport rabbitMqStreamOutboxTransport(Environment environment) {
            return new RabbitMqStreamOutboxTransport(environment);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(KafkaTemplate.class)
    static class KafkaTransportConfig {
        @Bean
        @ConditionalOnBean(KafkaTemplate.class)
        @ConditionalOnMissingBean(OutboxTransport.class)
        OutboxTransport kafkaOutboxTransport(KafkaTemplate<String, String> kafka) {
            return new KafkaOutboxTransport(kafka);
        }
    }
}
