package com.tenantly.crm.security;

import com.tenantly.crm.domain.Role;
import com.tenantly.crm.domain.TenantScopedEntity;
import com.tenantly.crm.web.error.UnauthorizedException;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Helpers for extracting the current authenticated user and enforcing record-level
 * ownership rules in the service layer.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static TenantlyPrincipal currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof TenantlyPrincipal principal)) {
            throw new UnauthorizedException("Authentication required");
        }
        return principal;
    }

    public static UUID currentUserId() {
        return currentPrincipal().userId();
    }

    /**
     * Enforces Salesforce-style record edit permissions within a tenant:
     * TENANT_ADMIN and SALES_MANAGER may edit any record in the tenant;
     * SALES_REP may edit only records they own; READ_ONLY may never mutate records.
     */
    public static void assertCanModify(TenantScopedEntity entity) {
        TenantlyPrincipal principal = currentPrincipal();
        Role role = principal.role();
        if (role == Role.TENANT_ADMIN || role == Role.SALES_MANAGER) {
            return;
        }
        if (role == Role.SALES_REP && entity.getOwnerId().equals(principal.userId())) {
            return;
        }
        throw new AccessDeniedException("Only the record owner or a manager/admin can modify this record");
    }
}
