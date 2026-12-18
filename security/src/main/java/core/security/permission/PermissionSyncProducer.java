package core.security.permission;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@AutoConfiguration(afterName = {
        "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
        "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration"
})
@ConditionalOnClass({KafkaTemplate.class, JsonMapper.class})
public class PermissionSyncProducer {

    private static final long SEND_TIMEOUT_SECONDS = 10;

    @Bean
    @ConditionalOnBean({KafkaTemplate.class, JsonMapper.class})
    @ConditionalOnMissingBean(PermissionRegistrar.class)
    PermissionRegistrar kafkaPermissionRegistrar(
            KafkaTemplate<String, String> kafka,
            JsonMapper mapper,
            @Value("${app.permission.sync-topic:identity.permission.sync}") String topic,
            @Value("${spring.application.name:unknown}") String serviceName
    ) {
        return permissions -> {
            // Nếu annotation không chỉ định resource thì fallback về tên service;
            List<PermissionEntry> payloadItems = permissions.stream()
                    .map(p -> p.resource() != null ? p : new PermissionEntry(p.code(), serviceName))
                    .toList();

            String payload = mapper.writeValueAsString(payloadItems);
            try {
                kafka.send(topic, serviceName, payload).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                log.info("Published {} permissions of service '{}' to topic '{}'",
                        payloadItems.size(), serviceName, topic);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while publishing permissions to " + topic, e);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to publish permissions to " + topic, e);
            }
        };
    }
}