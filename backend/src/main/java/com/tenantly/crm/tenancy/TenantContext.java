package com.tenantly.crm.tenancy;

import com.tenantly.crm.domain.PlanTier;
import java.util.Optional;
import java.util.UUID;

/**
 * Request-scoped holder for the authenticated tenant identity.
 * Populated exclusively from verified JWT claims by {@link com.tenantly.crm.security.JwtAuthenticationFilter}
 * and always cleared in a finally block to prevent cross-request ThreadLocal leakage on pooled servlet threads.
 */
public final class TenantContext {

    private static final ThreadLocal<TenantIdentity> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(TenantIdentity identity) {
        if (identity == null) {
            throw new IllegalArgumentException("TenantIdentity must not be null; use clear() instead");
        }
        CURRENT.set(identity);
    }

    public static Optional<TenantIdentity> get() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static UUID requireTenantId() {
        TenantIdentity identity = CURRENT.get();
        if (identity == null) {
            throw new IllegalStateException("No tenant bound to current execution context");
        }
        return identity.tenantId();
    }

    public static PlanTier requirePlanTier() {
        TenantIdentity identity = CURRENT.get();
        if (identity == null) {
            throw new IllegalStateException("No tenant bound to current execution context");
        }
        return identity.planTier();
    }

    public static void clear() {
        CURRENT.remove();
    }

    public record TenantIdentity(UUID tenantId, String tenantSlug, PlanTier planTier) {
    }
}
