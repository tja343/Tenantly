package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.Lead;
import com.tenantly.crm.domain.LeadStatus;
import java.time.Instant;
import java.util.UUID;
import java.util.Map;

public record LeadResponse(
    UUID id,
    UUID tenantId,
    UUID ownerId,
    String firstName,
    String lastName,
    String email,
    String phone,
    String company,
    String title,
    String source,
    LeadStatus status,
    UUID convertedAccountId,
    UUID convertedContactId,
    UUID convertedOpportunityId,
    Instant convertedAt,
    Instant createdAt,
    Instant updatedAt,
    UUID createdBy,
    Map<String, Object> customFields
) {
    public static LeadResponse from(Lead l) {
        return new LeadResponse(
            l.getId(),
            l.getTenantId(),
            l.getOwnerId(),
            l.getFirstName(),
            l.getLastName(),
            l.getEmail(),
            l.getPhone(),
            l.getCompany(),
            l.getTitle(),
            l.getSource(),
            l.getStatus(),
            l.getConvertedAccountId(),
            l.getConvertedContactId(),
            l.getConvertedOpportunityId(),
            l.getConvertedAt(),
            l.getCreatedAt(),
            l.getUpdatedAt(),
            l.getCreatedBy(),
            l.getCustomFields()
        );
    }
}
