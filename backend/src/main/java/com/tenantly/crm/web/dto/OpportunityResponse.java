package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.Opportunity;
import com.tenantly.crm.domain.OpportunityStage;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.Map;

public record OpportunityResponse(
    UUID id,
    UUID tenantId,
    UUID accountId,
    UUID primaryContactId,
    UUID ownerId,
    String name,
    OpportunityStage stage,
    BigDecimal amount,
    int probability,
    LocalDate closeDate,
    String description,
    Instant createdAt,
    Instant updatedAt,
    UUID createdBy,
    Map<String, Object> customFields
) {
    public static OpportunityResponse from(Opportunity o) {
        return new OpportunityResponse(
            o.getId(),
            o.getTenantId(),
            o.getAccountId(),
            o.getPrimaryContactId(),
            o.getOwnerId(),
            o.getName(),
            o.getStage(),
            o.getAmount(),
            o.getProbability(),
            o.getCloseDate(),
            o.getDescription(),
            o.getCreatedAt(),
            o.getUpdatedAt(),
            o.getCreatedBy(),
            o.getCustomFields()
        );
    }
}
