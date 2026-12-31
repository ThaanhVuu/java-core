package core.outbox;

import core.common.event.IntegrationEvent;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

public class OutboxWriter {
    private final OutboxStore store;
    private final JsonMapper mapper;

    OutboxWriter(OutboxStore store, JsonMapper mapper) {
        this.store = store;
        this.mapper = mapper;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void on(IntegrationEvent event) {
        store.insert(OutboxEvent.create(
                event.eventId(),
                event.topic(),
                event.key(),
                mapper.writeValueAsString(event),
                Instant.now()
        ));
    }
}
