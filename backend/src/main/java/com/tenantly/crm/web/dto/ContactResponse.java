package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.Contact;
import java.time.Instant;
import java.util.UUID;

public record ContactResponse(
    UUID id,
    UUID tenantId,
    UUID accountId,
    UUID ownerId,
    String firstName,
    String lastName,
    String email,
    String phone,
    String title,
    Instant createdAt,
    Instant updatedAt,
    UUID createdBy
) {
    public static ContactResponse from(Contact c) {
        return new ContactResponse(
            c.getId(),
            c.getTenantId(),
            c.getAccountId(),
            c.getOwnerId(),
            c.getFirstName(),
            c.getLastName(),
            c.getEmail(),
            c.getPhone(),
            c.getTitle(),
            c.getCreatedAt(),
            c.getUpdatedAt(),
            c.getCreatedBy()
        );
    }
}
