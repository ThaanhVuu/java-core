package core.outbox;

public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED
}
