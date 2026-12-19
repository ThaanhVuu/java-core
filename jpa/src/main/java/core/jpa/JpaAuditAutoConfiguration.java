package core.jpa;

import core.common.Actor;
import core.common.ActorProvider;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

@AutoConfiguration(afterName = {
        "core.security.config.SecurityAuditAutoConfiguration",
        "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration",
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration"
})
@ConditionalOnClass({AuditingEntityListener.class, EntityManagerFactory.class})
@ConditionalOnBean(EntityManagerFactory.class)
public class JpaAuditAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @EnableJpaAuditing
    static class AuditingConfig {
    }

    @Bean
    @ConditionalOnMissingBean(AuditorAware.class)
    AuditorAware<Actor> auditorAware(ObjectProvider<ActorProvider> actorProvider) {
        return () -> {
            ActorProvider provider = actorProvider.getIfAvailable();
            return Optional.of(provider != null ? provider.current() : Actor.SYSTEM);
        };
    }
}