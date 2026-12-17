package core.outbox;

import com.rabbitmq.stream.Environment;
import com.rabbitmq.stream.Message;
import com.rabbitmq.stream.Producer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class RabbitMqStreamOutboxTransport implements OutboxTransport, DisposableBean {

    private final Environment environment;
    private final Map<String, Producer> producers = new ConcurrentHashMap<>();

    public RabbitMqStreamOutboxTransport(Environment environment) {
        this.environment = environment;
    }

    @Override
    public CompletableFuture<Void> send(UUID eventId, String destination, String messageKey, String payload) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        try {
            Producer producer = producers.computeIfAbsent(
                    destination,
                    stream -> environment.producerBuilder().stream(stream).build()
            );
            Message message = producer.messageBuilder()
                    .properties()
                    .messageId(eventId.toString())
                    .subject(messageKey)
                    .messageBuilder()
                    .addData(payload.getBytes(StandardCharsets.UTF_8))
                    .build();
            producer.send(message, status -> {
                if (status.isConfirmed()) {
                    future.complete(null);
                } else {
                    future.completeExceptionally(new IllegalStateException(
                            "RabbitMQ stream publish rejected: code=" + status.getCode()));
                }
            });
        } catch (RuntimeException ex) {
            producers.remove(destination);
            future.completeExceptionally(ex);
        }
        return future;
    }

    @Override
    public void destroy() {
        producers.values().forEach(p -> {
            try {
                p.close();
            } catch (RuntimeException ex) {
                log.debug("Close RabbitMQ stream producer failed: {}", ex.getMessage());
            }
        });
        producers.clear();
    }
}
