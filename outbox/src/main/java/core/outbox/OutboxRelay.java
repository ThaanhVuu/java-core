package core.outbox;

import core.common.event.IntegrationEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
public class OutboxRelay implements DisposableBean {

    public static final String EVENT_ID_HEADER = "event-id";

    private final OutboxStore store;
    private final OutboxTransport transport;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final OutboxProperties props;

    private final ExecutorService fastPathExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "outbox-fast-path");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean scheduled = new AtomicBoolean(false);

    OutboxRelay(
            OutboxStore store,
            OutboxTransport transport,
            TransactionTemplate tx,
            Clock clock,
            OutboxProperties props
    ) {
        this.store = store;
        this.transport = transport;
        this.tx = tx;
        this.clock = clock;
        this.props = props;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommitted(IntegrationEvent ignored) {
        if (scheduled.compareAndSet(false, true)) {
            fastPathExecutor.execute(() -> {
                try {
                    scheduled.set(false);
                    publishPending();
                } catch (Exception ex) {
                    log.warn("Fast-path outbox relay thất bại, polling sẽ thử lại", ex);
                }
            });
        }
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-delay-ms:3000}")
    public void publishPending() {
        int batchSize = Math.max(1, props.getBatchSize());
        int maxBatches = Math.max(1, props.getMaxBatchesPerRun());
        for (int b = 0; b < maxBatches; b++) {
            Integer processed = tx.execute(status -> publishBatch(batchSize));
            if (processed == null || processed < batchSize) {
                break;
            }
        }
    }

    private int publishBatch(int batchSize) {
        List<OutboxEvent> batch = store.lockNextBatch(batchSize);
        if (batch.isEmpty()) {
            return 0;
        }
        List<CompletableFuture<Void>> futures = batch.stream()
                .map(e -> transport.send(e.getId(), e.getTopic(), e.getMessageKey(), e.getPayload()))
                .toList();

        Instant now = Instant.now(clock);
        int maxAttempts = props.getMaxAttempts();
        long timeoutSeconds = props.getSendTimeoutSeconds();
        for (int i = 0; i < batch.size(); i++) {
            OutboxEvent event = batch.get(i);
            try {
                futures.get(i).get(timeoutSeconds, TimeUnit.SECONDS);
                event.markPublished(now);
                store.markPublished(event.getId(), now);
            } catch (Exception ex) {
                if (ex instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                String err = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                event.recordFailure(err, maxAttempts);
                store.recordFailure(event.getId(), event.getAttempts(), event.getStatus(), event.getLastError());
                if (event.getStatus() == OutboxStatus.FAILED) {
                    log.error("Outbox event {} vượt quá {} lần thử, chuyển FAILED", event.getId(), maxAttempts, ex);
                } else {
                    log.warn("Gửi outbox event {} thất bại (lần {}/{}), sẽ thử lại",
                            event.getId(), event.getAttempts(), maxAttempts, ex);
                }
            }
        }
        return batch.size();
    }

    @Override
    public void destroy() {
        fastPathExecutor.shutdownNow();
    }
}
