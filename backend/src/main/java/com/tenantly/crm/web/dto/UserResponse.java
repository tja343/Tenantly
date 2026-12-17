package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Role;
import com.tenantly.crm.domain.User;
import java.util.UUID;

public record UserResponse(
    UUID id,
    UUID tenantId,
    String tenantSlug,
    String email,
    String fullName,
    Role role,
    PlanTier planTier,
    boolean active
) {
    public static UserResponse from(User user) {
        return new UserResponse(
            user.getId(),
            user.getTenantId(),
            user.getTenant().getSlug(),
            user.getEmail(),
            user.getFullName(),
            user.getRole(),
            user.getTenant().getPlanTier(),
            user.isActive()
        );
    }
}
