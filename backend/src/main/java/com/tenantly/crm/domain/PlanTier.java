package com.tenantly.crm.domain;

/**
 * Subscription tier for a tenant.
 * Used for per-tenant rate-limit quotas and low-cardinality observability tags.
 */
public enum PlanTier {
    FREE,
    PRO,
    ENTERPRISE
}
