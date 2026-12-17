package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "activities")
public class Activity extends TenantScopedEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 32)
    private CrmEntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false, length = 32)
    private ActivityType activityType;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(columnDefinition = "TEXT")
    private String body;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected Activity() {
    }

    public Activity(
        UUID id,
        UUID tenantId,
        UUID ownerId,
        UUID createdBy,
        CrmEntityType entityType,
        UUID entityId,
        ActivityType activityType,
        String subject,
        Instant occurredAt
    ) {
        super(id, tenantId, ownerId, createdBy);
        this.entityType = Objects.requireNonNull(entityType, "entityType must not be null");
        this.entityId = Objects.requireNonNull(entityId, "entityId must not be null");
        this.activityType = Objects.requireNonNull(activityType, "activityType must not be null");
        this.subject = Objects.requireNonNull(subject, "subject must not be null");
        this.occurredAt = occurredAt != null ? occurredAt : Instant.now();
    }

    public CrmEntityType getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public ActivityType getActivityType() {
        return activityType;
    }

    public void setActivityType(ActivityType activityType) {
        this.activityType = Objects.requireNonNull(activityType, "activityType must not be null");
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = Objects.requireNonNull(subject, "subject must not be null");
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}
