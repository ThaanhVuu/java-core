package core.inbox;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InboxGuardTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void processOnceRunsActionOnlyOnFirstClaim() {
        InboxStore store = mock(InboxStore.class);
        UUID eventId = UUID.randomUUID();
        when(store.insertIfAbsent(eventId, "order-consumer", NOW)).thenReturn(1, 0);

        InboxGuard guard = new InboxGuard(store, CLOCK);
        AtomicInteger runs = new AtomicInteger();

        assertTrue(guard.processOnce(eventId, "  order-consumer  ", runs::incrementAndGet));
        assertFalse(guard.processOnce(eventId, "order-consumer", runs::incrementAndGet));
        assertEquals(1, runs.get());
    }

    @Test
    void tryClaimRejectsBlankOrOverlongConsumer() {
        InboxGuard guard = new InboxGuard(mock(InboxStore.class), CLOCK);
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

        new InboxCleaner(store, tx, CLOCK, props).cleanUp();

        verify(store, times(3)).deleteProcessedBeforeBatch(NOW.minusSeconds(7L * 86400), 100);
    }
}
