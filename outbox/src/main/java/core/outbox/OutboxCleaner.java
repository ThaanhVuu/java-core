package core.outbox;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
public class OutboxCleaner {

    private final OutboxStore store;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final OutboxProperties props;

    OutboxCleaner(OutboxStore store, TransactionTemplate tx, Clock clock, OutboxProperties props) {
        this.store = store;
        this.tx = tx;
        this.clock = clock;
        this.props = props;
    }

    @Scheduled(cron = "${app.outbox.cleanup-cron:0 0 3 * * *}")
    public void cleanUp() {
        Instant cutoff = Instant.now(clock).minus(props.getRetentionDays(), ChronoUnit.DAYS);
        int batchSize = Math.max(1, props.getCleanupBatchSize());
        int totalDeleted = 0;
        int deleted;
        do {
            Integer count = tx.execute(status -> store.deletePublishedBeforeBatch(cutoff, batchSize));
            deleted = count != null ? count : 0;
            totalDeleted += deleted;
        } while (deleted >= batchSize);
        if (totalDeleted > 0) {
            log.info("Đã xóa {} outbox event cũ", totalDeleted);
        }
    }
}
