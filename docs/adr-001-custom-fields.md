# ADR 001: Store tenant custom fields in JSONB

**Status:** Accepted for Phase 3  
**Date:** 2026-12-17

## Context

Each tenant may add fields to Accounts, Contacts, Leads, and Opportunities. Definitions need a type, required flag, picklist choices, and basic validation rules. Most CRM fields remain stable relational columns; custom fields are tenant-specific and should not require a schema migration for each tenant.

## Options considered

| Option | Benefits | Costs |
| --- | --- | --- |
| JSONB values on each record | Keeps a record and its custom values together; one write transaction; flexible per-tenant shapes; PostgreSQL GIN containment indexes | Type enforcement is in application code; arbitrary ordering has limited index support; JSON paths need careful query validation |
| EAV value rows | Each value is relational and can be indexed individually; flexible per-tenant schemas | Adds joins and rows to common record reads; enforces value types through application logic anyway; filtering several fields complicates SQL and pagination |
| Tenant-specific columns/tables | Strong relational types and direct indexes | Requires runtime DDL, migration coordination, and schema growth as tenants customize |

## Decision

Keep field definitions in the tenant-scoped `custom_field_definitions` table and values in a `custom_fields JSONB` column on each of the four CRM tables. Definitions contain an object type, stable key, display label, field type, required flag, picklist options, and JSON validation rules. The field key and type are stable after creation; edits change the label and validation configuration.

The API validates custom values against the active tenant's definitions before writing. JSONB containment filters use a GIN `jsonb_path_ops` index. Sorting resolves the field definition first, then binds the validated field key as a query parameter. Table names and sort directions come from server-side allowlists/enums. All native queries include `tenant_id` and soft-delete predicates; PostgreSQL RLS remains the second enforcement layer.

## Consequences and limits

- Adding a field does not alter the physical schema, and ordinary CRM reads do not join an EAV table.
- Validation and picklist rules are application-enforced; clients cannot write arbitrary keys through the REST API.
- GIN accelerates JSONB containment filters. Sorting by a tenant-defined key is computed and may require an in-memory/database sort; it is not promised to be index-backed.
- Field definitions are tenant-isolated by both explicit tenant predicates and RLS. Deleting a definition removes that key from the tenant's matching records in the same transaction.
- Changing validation rules affects future writes. Existing values are not automatically rewritten; stricter changes should be applied after inspecting/backfilling stored values.
- If query patterns later require frequent filtering/sorting across many custom fields at high volume, benchmark expression indexes or a targeted EAV/read model before changing the storage model.
