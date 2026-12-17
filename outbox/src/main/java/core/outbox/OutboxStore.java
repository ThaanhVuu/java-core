package core.outbox;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

class OutboxStore {

    private static final Pattern SAFE_SCHEMA = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");

    private final JdbcClient jdbc;
    private final String insertSql;
    private final String lockNextBatchSql;
    private final String markPublishedSql;
    private final String recordFailureSql;
    private final String deletePublishedBatchSql;

    OutboxStore(JdbcClient jdbc, String schema) {
        if (schema == null || !SAFE_SCHEMA.matcher(schema).matches()) {
            throw new IllegalArgumentException("Invalid outbox schema name: " + schema);
        }
        this.jdbc = jdbc;
        String table = schema + ".outbox_event";
        this.insertSql = """
                insert into %s (id, topic, message_key, payload, status, attempts, created_at)
                values (?, ?, ?, ?, 'PENDING', 0, ?)
                """.formatted(table);
        this.lockNextBatchSql = """
                select id, topic, message_key, payload, status, attempts, last_error, created_at, published_at
                from %s
                where status = 'PENDING'
                order by created_at, id
                limit ?
                for update skip locked
                """.formatted(table);
        this.markPublishedSql = """
                update %s
                set status = 'PUBLISHED', published_at = ?, last_error = null
                where id = ?
                """.formatted(table);
        this.recordFailureSql = """
                update %s
                set attempts = ?, status = ?, last_error = ?
                where id = ?
                """.formatted(table);
        this.deletePublishedBatchSql = """
                delete from %s
                where ctid in (
                    select ctid from %s
                    where status = 'PUBLISHED' and published_at < ?
                    limit ?
                )
                """.formatted(table, table);
    }

    void insert(OutboxEvent event) {
        jdbc.sql(insertSql)
                .param(event.getId())
                .param(event.getTopic())
                .param(event.getMessageKey())
                .param(event.getPayload())
                .param(Timestamp.from(event.getCreatedAt()))
                .update();
    }

    List<OutboxEvent> lockNextBatch(int limit) {
        return jdbc.sql(lockNextBatchSql)
                .param(limit)
                .query((rs, rowNum) -> {
                    Timestamp publishedTs = rs.getTimestamp("published_at");
                    return OutboxEvent.rehydrate(
                            rs.getObject("id", UUID.class),
                            rs.getString("topic"),
                            rs.getString("message_key"),
                            rs.getString("payload"),
                            OutboxStatus.valueOf(rs.getString("status")),
                            rs.getInt("attempts"),
                            rs.getString("last_error"),
                            rs.getTimestamp("created_at").toInstant(),
                            publishedTs != null ? publishedTs.toInstant() : null
                    );
                })
                .list();
    }

    void markPublished(UUID id, Instant publishedAt) {
        jdbc.sql(markPublishedSql)
                .param(Timestamp.from(publishedAt))
                .param(id)
                .update();
    }

    void recordFailure(UUID id, int attempts, OutboxStatus status, String lastError) {
        jdbc.sql(recordFailureSql)
                .param(attempts)
                .param(status.name())
                .param(lastError)
                .param(id)
                .update();
    }

    int deletePublishedBeforeBatch(Instant before, int batchSize) {
        return jdbc.sql(deletePublishedBatchSql)
                .param(Timestamp.from(before))
                .param(batchSize)
                .update();
    }
}
