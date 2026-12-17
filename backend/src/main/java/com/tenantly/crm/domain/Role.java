package com.tenantly.crm.domain;

/**
 * Tenant-scoped RBAC roles ordered from highest to lowest privilege.
 */
public enum Role {
    TENANT_ADMIN,
    SALES_MANAGER,
    SALES_REP,
    READ_ONLY
}
