package core.outbox;

import core.common.Guard;
import core.common.UUIDv7;

import java.time.Instant;
import java.util.UUID;

public class OutboxEvent {
    private final UUID id;
    private final String topic;
    private final String messageKey;
    private final String payload;
    private OutboxStatus status;
    private int attempts;
    private String lastError;
    private final Instant createdAt;
    private Instant publishedAt;

    private OutboxEvent(
            UUID id,
            String topic,
            String messageKey,
            String payload,
            OutboxStatus status,
            int attempts,
            String lastError,
            Instant createdAt,
            Instant publishedAt
    ) {
        this.id = Guard.notNullInvariant(id, "id");
        this.topic = Guard.notNullInvariant(topic, "topic");
        this.messageKey = Guard.notNullInvariant(messageKey, "messageKey");
        this.payload = Guard.notNullInvariant(payload, "payload");
        this.status = Guard.notNullInvariant(status, "status");
        this.attempts = attempts;
        this.lastError = lastError;
        this.createdAt = Guard.notNullInvariant(createdAt, "createdAt");
        this.publishedAt = publishedAt;
    }

    public static OutboxEvent create(String topic, String messageKey, String payload, Instant now) {
        return create(null, topic, messageKey, payload, now);
    }

    public static OutboxEvent create(UUID id, String topic, String messageKey, String payload, Instant now) {
        return new OutboxEvent(
                id != null ? id : UUIDv7.generate(),
                topic,
                messageKey,
                payload,
                OutboxStatus.PENDING,
                0,
                null,
                now,
                null
        );
    }

    static OutboxEvent rehydrate(
            UUID id,
            String topic,
            String messageKey,
            String payload,
            OutboxStatus status,
            int attempts,
            String lastError,
            Instant createdAt,
            Instant publishedAt
    ) {
        return new OutboxEvent(id, topic, messageKey, payload, status, attempts, lastError, createdAt, publishedAt);
    }

    public void markPublished(Instant now) {
        this.status = OutboxStatus.PUBLISHED;
        this.publishedAt = Guard.notNullInvariant(now, "now");
        this.lastError = null;
    }

    public void recordFailure(String error, int maxAttempts) {
        this.attempts++;
        this.lastError = error;
        if (this.attempts >= maxAttempts) {
            this.status = OutboxStatus.FAILED;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getTopic() {
        return topic;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public String getPayload() {
        return payload;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
