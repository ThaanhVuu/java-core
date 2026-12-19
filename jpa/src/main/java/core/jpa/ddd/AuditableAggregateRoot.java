package core.jpa.ddd;

import core.common.Actor;
import core.common.Guard;
import core.common.exception.AppException;
import core.common.exception.CommonError;
import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditableAggregateRoot<A extends AbstractAggregateRoot<A>>
        extends AbstractAggregateRoot<A> {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "created_by", columnDefinition = "jsonb", nullable = false, updatable = false)
    private Actor createdBy;

    @LastModifiedBy
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "updated_by", columnDefinition = "jsonb", nullable = false)
    private Actor updatedBy;

    // Phải là Long (wrapper): Spring Data coi version == null là entity mới và gọi thẳng persist
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public Long getVersion() {
        return version;
    }

    public void checkVersion(Long expected) {
        Guard.notNull(expected, CommonError.commonRequired("version"));
        if (!expected.equals(version)) {
            throw AppException.conflict(CommonError.commonStaleData());
        }
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Actor getCreatedBy() {
        return createdBy;
    }

    public Actor getUpdatedBy() {
        return updatedBy;
    }
}