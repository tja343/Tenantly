package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.PlanTier;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterTenantRequest(
    @NotBlank @Size(min = 2, max = 150)
    String tenantName,

    @NotBlank
    @Pattern(
        regexp = "^[a-z0-9][a-z0-9-]{1,62}[a-z0-9]$",
        message = "tenantSlug must be 3-64 lowercase alphanumeric characters or hyphens"
    )
    String tenantSlug,

    @NotBlank @Size(min = 2, max = 150)
    String adminFullName,

    @NotBlank @Email @Size(max = 255)
    String adminEmail,

    @NotBlank @Size(min = 8, max = 100)
    String password,

    PlanTier planTier
) {
}
