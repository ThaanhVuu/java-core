package core.outbox;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@FunctionalInterface
public interface OutboxTransport {

    CompletableFuture<Void> send(UUID eventId, String destination, String messageKey, String payload);
}
