package core.inbox;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(InboxProperties.class)
public class InboxAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    InboxStore inboxStore(JdbcClient jdbc, InboxProperties props) {
        return new InboxStore(jdbc, props.getSchema());
    }

    @Bean
    @ConditionalOnMissingBean
    InboxGuard inboxGuard(InboxStore store, Clock clock) {
        return new InboxGuard(store, clock);
    }

    @Bean
    @ConditionalOnMissingBean
    InboxCleaner inboxCleaner(InboxStore store, TransactionTemplate tx, Clock clock, InboxProperties props) {
        return new InboxCleaner(store, tx, clock, props);
    }
}
