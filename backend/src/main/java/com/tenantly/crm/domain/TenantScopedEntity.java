package com.tenantly.crm.domain;

import com.tenantly.crm.tenancy.TenantContext;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;
import org.hibernate.annotations.SQLRestriction;

/**
 * Base class for all tenant-owned CRM records.
 * Combines Hibernate's tenant filter (Layer 1) with soft-delete restriction
 * and standard audit columns. Note that EntityManager.find() by PK bypasses
 * Hibernate @Filter, so repositories also scope lookups by tenantId and
 * PostgreSQL RLS provides Layer 2 enforcement at the database level.
 */
@MappedSuperclass
@FilterDef(
    name = TenantScopedEntity.TENANT_FILTER,
    parameters = @ParamDef(name = TenantScopedEntity.TENANT_ID_PARAM, type = UUID.class)
)
@Filter(name = TenantScopedEntity.TENANT_FILTER, condition = "tenant_id = :" + TenantScopedEntity.TENANT_ID_PARAM)
@SQLRestriction("deleted_at IS NULL")
public abstract class TenantScopedEntity {

    public static final String TENANT_FILTER = "tenantFilter";
    public static final String TENANT_ID_PARAM = "tenantId";

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected TenantScopedEntity() {
    }

    protected TenantScopedEntity(UUID id, UUID tenantId, UUID ownerId, UUID createdBy) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId must not be null");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId must not be null");
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy must not be null");
    }

    @PrePersist
    protected void onCreate() {
        if (this.tenantId == null) {
            this.tenantId = TenantContext.requireTenantId();
        }
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void softDelete(Instant now) {
        this.deletedAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId must not be null");
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TenantScopedEntity that = (TenantScopedEntity) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
