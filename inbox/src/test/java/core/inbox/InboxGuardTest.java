package core.inbox;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InboxGuardTest {

    @Test
    void processOnceRunsActionOnlyOnFirstClaim() {
        InboxStore store = mock(InboxStore.class);
        UUID eventId = UUID.randomUUID();
        when(store.insertIfAbsent(eq(eventId), eq("order-consumer"), any(Instant.class))).thenReturn(1, 0);

        InboxGuard guard = new InboxGuard(store);
        AtomicInteger runs = new AtomicInteger();

        assertTrue(guard.processOnce(eventId, "  order-consumer  ", runs::incrementAndGet));
        assertFalse(guard.processOnce(eventId, "order-consumer", runs::incrementAndGet));
        assertEquals(1, runs.get());
    }

    @Test
    void tryClaimRejectsBlankOrOverlongConsumer() {
        InboxGuard guard = new InboxGuard(mock(InboxStore.class));
        UUID eventId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () -> guard.tryClaim(eventId, "   "));
        assertThrows(IllegalArgumentException.class, () -> guard.tryClaim(eventId, "a".repeat(129)));
    }

    @Test
    void inboxStoreRejectsUnsafeSchemaName() {
        JdbcClient jdbc = mock(JdbcClient.class);
        assertThrows(IllegalArgumentException.class, () -> new InboxStore(jdbc, "public; drop table x"));
        assertDoesNotThrow(() -> new InboxStore(jdbc, "public"));
    }

    @Test
    void cleanerLoopsUntilBatchSmallerThanLimit() {
        InboxStore store = mock(InboxStore.class);
        TransactionTemplate tx = mock(TransactionTemplate.class);
        when(tx.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
        when(store.deleteProcessedBeforeBatch(any(), eq(100))).thenReturn(100, 100, 23);

        InboxProperties props = new InboxProperties();
        props.setCleanupBatchSize(100);
        props.setRetentionDays(7);

        new InboxCleaner(store, tx, props).cleanUp();

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(store, times(3)).deleteProcessedBeforeBatch(cutoff.capture(), eq(100));
        Instant expected = Instant.now().minusSeconds(7L * 86400);
        assertTrue(Duration.between(cutoff.getValue(), expected).abs().toMinutes() < 1);
    }
}
