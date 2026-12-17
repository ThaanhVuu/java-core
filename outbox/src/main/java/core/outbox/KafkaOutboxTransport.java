package core.outbox;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class KafkaOutboxTransport implements OutboxTransport {

    private final KafkaTemplate<String, String> kafka;

    public KafkaOutboxTransport(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @Override
    public CompletableFuture<Void> send(UUID eventId, String destination, String messageKey, String payload) {
        ProducerRecord<String, String> record = new ProducerRecord<>(destination, messageKey, payload);
        record.headers().add(OutboxRelay.EVENT_ID_HEADER, eventId.toString().getBytes(StandardCharsets.UTF_8));
        return kafka.send(record).thenApply(ignored -> null);
    }
}
