package core.inbox;

import core.common.Guard;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Slf4j
public class InboxGuard {

    static final int MAX_CONSUMER_LENGTH = 128;

    private final InboxStore store;

    InboxGuard(InboxStore store) {
        this.store = store;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean tryClaim(UUID eventId, String consumer) {
        return claim(eventId, consumer);
    }

    @Transactional
    public boolean processOnce(UUID eventId, String consumer, Runnable action) {
        Guard.notNullInvariant(action, "action");
        if (!claim(eventId, consumer)) {
            log.debug("Bỏ qua event trùng {} cho consumer '{}'", eventId, consumer);
            return false;
        }
        action.run();
        return true;
    }

    private boolean claim(UUID eventId, String consumer) {
        Guard.notNullInvariant(eventId, "eventId");
        Guard.notNullInvariant(consumer, "consumer");
        String normalized = consumer.strip();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("consumer must not be blank");
        }
        if (normalized.length() > MAX_CONSUMER_LENGTH) {
            throw new IllegalArgumentException("consumer length must be <= " + MAX_CONSUMER_LENGTH);
        }
        return store.insertIfAbsent(eventId, normalized, Instant.now()) == 1;
    }
}
