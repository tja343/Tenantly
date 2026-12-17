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
