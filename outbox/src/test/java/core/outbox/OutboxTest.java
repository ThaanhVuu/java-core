package core.outbox;

import core.common.event.IntegrationEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class OutboxTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    record SampleEvent(UUID eventId, Instant occurredAt, String topic, String key) implements IntegrationEvent {}

    @Test
    void writerPreservesIntegrationEventId() {
        OutboxStore store = mock(OutboxStore.class);
        OutboxWriter writer = new OutboxWriter(store, JsonMapper.builder().build());
        UUID eventId = UUID.randomUUID();

        writer.on(new SampleEvent(eventId, NOW, "saas.ecommerce", "k1"));

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(store).insert(captor.capture());
        assertEquals(eventId, captor.getValue().getId());
        assertEquals("saas.ecommerce", captor.getValue().getTopic());
    }

    @Test
    void storeRejectsUnsafeSchema() {
        JdbcClient jdbc = mock(JdbcClient.class);
        assertThrows(IllegalArgumentException.class, () -> new OutboxStore(jdbc, "ecommerce; drop table x"));
        assertDoesNotThrow(() -> new OutboxStore(jdbc, "ecommerce"));
    }

    @Test
    void relayDrainsMultipleBatchesViaTransport() {
        OutboxStore store = mock(OutboxStore.class);
        OutboxTransport transport = mock(OutboxTransport.class);
        TransactionTemplate tx = mock(TransactionTemplate.class);
        when(tx.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
        when(transport.send(any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));

        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        UUID id3 = UUID.randomUUID();
        OutboxEvent e1 = OutboxEvent.create(id1, "saas.ecommerce", "k1", "{}", NOW);
        OutboxEvent e2 = OutboxEvent.create(id2, "saas.ecommerce", "k2", "{}", NOW);
        OutboxEvent e3 = OutboxEvent.create(id3, "saas.ecommerce", "k3", "{}", NOW);

        when(store.lockNextBatch(2)).thenReturn(List.of(e1, e2), List.of(e3));

        OutboxProperties props = new OutboxProperties();
        props.setBatchSize(2);
        props.setMaxBatchesPerRun(5);

        OutboxRelay relay = new OutboxRelay(store, transport, tx, props);
        try {
            relay.publishPending();
        } finally {
            relay.destroy();
        }

        verify(transport, times(3)).send(any(), eq("saas.ecommerce"), any(), eq("{}"));
        verify(store).markPublished(eq(id1), any(Instant.class));
        verify(store).markPublished(eq(id2), any(Instant.class));
        verify(store).markPublished(eq(id3), any(Instant.class));
    }

    @Test
    void cleanerDeletesInBatches() {
        OutboxStore store = mock(OutboxStore.class);
        TransactionTemplate tx = mock(TransactionTemplate.class);
        when(tx.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
        when(store.deletePublishedBeforeBatch(any(), eq(50))).thenReturn(50, 12);

        OutboxProperties props = new OutboxProperties();
        props.setCleanupBatchSize(50);
        props.setRetentionDays(7);

        new OutboxCleaner(store, tx, props).cleanUp();

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(store, times(2)).deletePublishedBeforeBatch(cutoff.capture(), eq(50));
        Instant expected = Instant.now().minusSeconds(7L * 86400);
        assertTrue(Duration.between(cutoff.getValue(), expected).abs().toMinutes() < 1);
    }
}
