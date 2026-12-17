package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.AuditLog;
import com.tenantly.crm.domain.CrmEntityType;
import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
    UUID id,
    UUID tenantId,
    UUID actorId,
    CrmEntityType entityType,
    UUID entityId,
    String action,
    String details,
    Instant createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
            log.getId(),
            log.getTenantId(),
            log.getActorId(),
            log.getEntityType(),
            log.getEntityId(),
            log.getAction(),
            log.getDetails(),
            log.getCreatedAt()
        );
    }
}
