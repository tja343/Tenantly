# Tenantly Architecture

## Overview

Tenantly is a shared-database, shared-schema multi-tenant mini-CRM platform modeled after enterprise SaaS architectures.

```mermaid
flowchart LR
    Client["React / TypeScript SPA"] --> API["Spring Boot API"]
    API --> Security["JwtAuthenticationFilter + TenantContext"]
    Security --> RateLimit["Redis Token Bucket (Phase 4)"]
    Security --> Services["CRM Services + RBAC (@PreAuthorize)"]
    Services --> Cache["Redis Cache-Aside (Phase 4)"]
    Services --> DB["PostgreSQL 16 (Hibernate Filter + RLS)"]
    Services --> MQ["RabbitMQ Workers (Phase 5)"]
    MQ --> SF["Salesforce REST API Sync (Phase 8)"]
    API --> Obs["Micrometer -> Prometheus -> Grafana (Phase 6)"]
```

## Phase 1 Security & Identity Decisions

- **Tenant-scoped authentication:** Users authenticate via `(tenantSlug, email, password)` so email uniqueness is scoped per tenant (`uq_users_tenant_email`) rather than globally across organizations.
- **Stateless JWT + DB-backed Refresh Token Rotation:** Access tokens are short-lived HMAC-SHA256 JWTs carrying `tid` (tenant UUID), `tslug`, `role`, and `tier`. Refresh tokens are 256-bit opaque secrets stored as SHA-256 hashes; reusing an already-rotated token revokes all active sessions for that user in the tenant.
- **Non-superuser DB role (`tenantly_app`):** Flyway runs as the schema owner (`tenantly_owner`) so migrations can create tables and PostgreSQL Row-Level Security policies, while the runtime application connects as `tenantly_app` (`NOBYPASSRLS`) so RLS is genuinely enforced in Phase 2+.

## Phase 2 CRM Domain and Tenant Isolation

- **Tenant-owned records:** Accounts, contacts, leads, opportunities, activities, and audit logs carry a `tenant_id`. CRM entities share audit timestamps, ownership, creator, and soft-delete fields through `TenantScopedEntity`.
- **Dual tenant enforcement:** Transactional service calls bind the authenticated `TenantContext` UUID to Hibernate's `tenantFilter` and, on PostgreSQL, to the transaction-local `app.current_tenant_id` setting. All user-facing repository lookups also include `tenantId`; PostgreSQL RLS applies `USING` and `WITH CHECK` policies to every tenant-owned table and fails closed without a tenant setting.
- **Soft deletes:** Hibernate's `@SQLRestriction` excludes deleted CRM records from ordinary reads. Delete operations mark `deleted_at`; they do not physically remove records.
- **CRM API:** `/api/v1/accounts`, `/contacts`, `/leads`, `/opportunities`, `/activities`, and `/audit-logs` expose validated DTOs. Leads convert atomically into an account and contact, with an optional opportunity, and the conversion is recorded in the audit log.
- **RBAC:** `TENANT_ADMIN`, `SALES_MANAGER`, and `SALES_REP` can create CRM records; only tenant admins and sales managers can delete them. Sales reps can update records they own. All authenticated roles, including `READ_ONLY`, can read tenant data. Role checks are enforced in service methods, with ownership checks for record mutations.
- **Verification:** Unit tests cover lead tenant scoping and conversion invariants; H2 integration coverage exercises the Hibernate filter; an opt-in Testcontainers PostgreSQL test verifies tenant-scoped reads and rejected cross-tenant writes under a `NOBYPASSRLS` role.

## Phase 3 Tenant-Defined Custom Fields

- **Definitions:** `custom_field_definitions` stores each tenant's object-specific field key, label, type, required flag, picklist options, and validation rules. Keys and types stay stable after creation; managers/admins can manage definitions.
- **Values:** Accounts, Contacts, Leads, and Opportunities store custom values in a `custom_fields JSONB` column. Write requests are checked against the current tenant's definitions before persistence; definitions are never accepted from the client as authority.
- **Querying:** List endpoints accept `filterField`/`filterValue` and `sortField`/`direction`. Filter and sort keys must resolve to active definitions for the current tenant and object. JSONB containment filters use GIN indexes; custom-field sorting is computed.
- **Deletion:** Removing a definition also removes its key from that tenant's records in the same transaction to avoid orphaned custom data.
- **Trade-off:** JSONB keeps common reads and record writes simple while avoiding per-tenant DDL. The ADR documents validation, indexing, sorting, and EAV alternatives in `docs/adr-001-custom-fields.md`.
