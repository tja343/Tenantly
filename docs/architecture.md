# Tenantly Architecture

## Overview

Tenantly is a shared-database, shared-schema multi-tenant mini-CRM platform modeled after enterprise SaaS architectures.

```mermaid
flowchart LR
    Client["React / TypeScript SPA"] --> API["Spring Boot API"]
    API --> Security["JwtAuthenticationFilter + TenantContext"]
    Security --> RateLimit["Redis Lua Token Bucket (Phase 4)"]
    RateLimit --> Services["CRM Services + RBAC (@PreAuthorize)"]
    Services --> Cache["Tenant-Prefixed Redis Cache (Phase 4)"]
    Services --> DB["PostgreSQL 16 (Hibernate Filter + RLS)"]
    Services --> MQ["Kafka Workers (Phase 5; selected)"]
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

## Phase 4 Read Performance and Tenant Quotas

- **Cache-aside:** Account detail responses and object-specific custom-field definitions are cached in Redis. Keys include a tenant hash tag; writes evict after the database transaction commits. Redis outages fall back to the database, and cache hits/misses are counted without tenant-id metric tags.
- **Rate limits:** An atomic Redis Lua token bucket is applied after JWT authentication, keyed by tenant and configured by plan tier. Defaults are 60/1 token per second for FREE, 300/5 for PRO, and 1200/20 for ENTERPRISE (capacity/refill). Rejections return 429 and `Retry-After`; Redis failures fail open and increment a tier-only metric.
- **Pagination:** CRM list APIs return `items` and a signed `nextCursor`. Cursors bind the tenant, object, filters, and sort to prevent accidental reuse with a different query. Page size defaults to 50 and is capped at 100. Keyset order uses `(created_at DESC, id DESC)` or a validated custom-field sort with those columns as tie-breakers.
- **Indexes:** V4 adds active-row keyset indexes for the list query shapes and replaces the Phase 2 indexes used by those paths. V3 GIN indexes support JSONB containment filters.
- **Broker choice:** Kafka was selected for Phase 5 queue workers; worker implementation and local broker deployment remain in that phase.
- **Query plan reproduction:** `PostgresKeysetPlanIntegrationTest` seeds 100,000 accounts and prints `EXPLAIN (ANALYZE, BUFFERS)` before and after V4 indexes. The measured plan and timing depend on PostgreSQL and host configuration; see `docs/performance/keyset-query-plan.md`.
