package core.inbox;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

class InboxStore {

    private static final Pattern SAFE_SCHEMA = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");

    private final JdbcClient jdbc;
    private final String insertSql;
    private final String deleteBatchSql;

    InboxStore(JdbcClient jdbc, String schema) {
        if (schema == null || !SAFE_SCHEMA.matcher(schema).matches()) {
            throw new IllegalArgumentException("Invalid inbox schema name: " + schema);
        }
        this.jdbc = jdbc;
        String table = schema + ".inbox_event";
        this.insertSql = """
                insert into %s (event_id, consumer, processed_at)
                values (?, ?, ?)
                on conflict (event_id, consumer) do nothing
                """.formatted(table);
        this.deleteBatchSql = """
                delete from %s
                where ctid in (
                    select ctid from %s
                    where processed_at < ?
                    limit ?
                )
                """.formatted(table, table);
    }

    int insertIfAbsent(UUID eventId, String consumer, Instant processedAt) {
        return jdbc.sql(insertSql)
                .param(eventId)
                .param(consumer)
                .param(Timestamp.from(processedAt))
                .update();
    }

    int deleteProcessedBeforeBatch(Instant before, int batchSize) {
        return jdbc.sql(deleteBatchSql)
                .param(Timestamp.from(before))
                .param(batchSize)
                .update();
    }
}
