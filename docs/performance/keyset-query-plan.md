# Account list query plan comparison

## Query under test

The most common CRM list read returns the newest active records for one tenant. Keyset pagination requests a page with the last seen `(created_at, id)` pair rather than scanning and discarding an ever-growing offset:

```sql
SELECT id, name, created_at
FROM accounts
WHERE tenant_id = :tenant_id
  AND deleted_at IS NULL
ORDER BY created_at DESC, id DESC
LIMIT 50;
```

## Before and after indexes

Before V4, the matching Phase 2 index is `idx_accounts_tenant_active (tenant_id, deleted_at, created_at DESC, id ASC)`. It contains soft-deleted entries and its final key points in the opposite direction from the API's `id DESC` tie-breaker, which can require extra sorting when timestamps tie.

After V4, `idx_accounts_tenant_created_keyset (tenant_id, created_at DESC, id DESC) WHERE deleted_at IS NULL` contains only live rows and matches the query's tenant and order keys directly. The list uses a bounded `LIMIT`, so the scan can stop after one page.

`PostgresKeysetPlanIntegrationTest` runs `EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)` against PostgreSQL 16 with 100,000 seeded rows. It migrates through V3, captures the before plan, applies V4, captures the after plan, and asserts that PostgreSQL uses the respective indexes. The complete plans, including actual time and buffer counts, are printed in the test output.

## Reproducing locally

Run the backend tests with Docker available:

```powershell
cd backend
.\mvnw.cmd -Dtest=PostgresKeysetPlanIntegrationTest test
```

Planner choices and timings vary with PostgreSQL settings and host hardware. This environment has no Docker daemon or local PostgreSQL server, so it could not capture a truthful numeric before/after timing here; the Testcontainers run provides those measurements in CI or a Docker-enabled development machine.
