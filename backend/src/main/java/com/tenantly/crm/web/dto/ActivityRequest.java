package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.ActivityType;
import com.tenantly.crm.domain.CrmEntityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record ActivityRequest(
    @NotNull CrmEntityType entityType,
    @NotNull UUID entityId,
    @NotNull ActivityType activityType,
    @NotBlank @Size(max = 200) String subject,
    String body,
    Instant occurredAt
) {
}
