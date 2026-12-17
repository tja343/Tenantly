package com.tenantly.crm.security;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Role;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Authenticated user principal stored in Spring SecurityContext.
 */
public record TenantlyPrincipal(
    UUID userId,
    UUID tenantId,
    String tenantSlug,
    String email,
    Role role,
    PlanTier planTier
) {
    public Collection<? extends GrantedAuthority> authorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
}
