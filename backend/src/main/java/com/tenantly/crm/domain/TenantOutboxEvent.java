package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Filter;

@Entity
@Table(name = "tenant_outbox_events")
@Filter(name = TenantScopedEntity.TENANT_FILTER,
    condition = "tenant_id = :" + TenantScopedEntity.TENANT_ID_PARAM)
public class TenantOutboxEvent {
    @Id private UUID id;
    @Column(name = "tenant_id", nullable = false, updatable = false) private UUID tenantId;
    @Column(name = "owner_id", nullable = false, updatable = false) private UUID ownerId;
    @Column(name = "created_by", nullable = false, updatable = false) private UUID createdBy;
    @Column(name = "event_type", nullable = false, updatable = false, length = 80) private String eventType;
    @Column(nullable = false, columnDefinition = "TEXT") private String payload;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(nullable = false) private int attempts;
    @Column(name = "last_error", columnDefinition = "TEXT") private String lastError;

    protected TenantOutboxEvent() { }

    public TenantOutboxEvent(UUID id, UUID tenantId, UUID ownerId, UUID createdBy, String eventType, String payload) {
        this.id = id; this.tenantId = tenantId; this.ownerId = ownerId; this.createdBy = createdBy;
        this.eventType = eventType; this.payload = payload;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getOwnerId() { return ownerId; }
    public UUID getCreatedBy() { return createdBy; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public void markPublished(Instant now) { publishedAt = now; lastError = null; }
    public void recordFailure(String message) { attempts++; lastError = message.length() > 1000 ? message.substring(0, 1000) : message; }
}
