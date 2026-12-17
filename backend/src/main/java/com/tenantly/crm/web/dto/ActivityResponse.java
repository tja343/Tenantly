package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.Activity;
import com.tenantly.crm.domain.ActivityType;
import com.tenantly.crm.domain.CrmEntityType;
import java.time.Instant;
import java.util.UUID;

public record ActivityResponse(
    UUID id,
    UUID tenantId,
    UUID ownerId,
    CrmEntityType entityType,
    UUID entityId,
    ActivityType activityType,
    String subject,
    String body,
    Instant occurredAt,
    Instant createdAt,
    UUID createdBy
) {
    public static ActivityResponse from(Activity a) {
        return new ActivityResponse(
            a.getId(),
            a.getTenantId(),
            a.getOwnerId(),
            a.getEntityType(),
            a.getEntityId(),
            a.getActivityType(),
            a.getSubject(),
            a.getBody(),
            a.getOccurredAt(),
            a.getCreatedAt(),
            a.getCreatedBy()
        );
    }
}
