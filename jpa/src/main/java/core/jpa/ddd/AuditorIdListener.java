package core.jpa.ddd;

import core.common.AuditorIdProvider;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import org.springframework.beans.factory.ObjectProvider;

import java.util.UUID;

/**
 * Điền {@code created_by_id}/{@code updated_by_id} cho {@link AuditableAggregateRoot}. Spring Data
 * Auditing chỉ cho một giá trị người thao tác (email), nên id đi riêng qua {@link AuditorIdProvider}.
 * Hibernate tạo listener qua Spring bean container nên constructor được inject.
 */
public class AuditorIdListener {

    private final ObjectProvider<AuditorIdProvider> provider;

    public AuditorIdListener(ObjectProvider<AuditorIdProvider> provider) {
        this.provider = provider;
    }

    @PrePersist
    void onCreate(Object entity) {
        if (entity instanceof AuditableAggregateRoot<?> root) {
            root.stampCreatedBy(currentId());
        }
    }

    @PreUpdate
    void onUpdate(Object entity) {
        if (entity instanceof AuditableAggregateRoot<?> root) {
            root.stampUpdatedBy(currentId());
        }
    }

    private UUID currentId() {
        AuditorIdProvider p = provider.getIfAvailable();
        return p == null ? null : p.currentUserId().orElse(null);
    }
}
