-- Keyset list queries consistently use tenant scope, active rows, then created_at/id order.
-- Partial indexes omit soft-deleted rows and keep the hot read path compact.
CREATE INDEX idx_accounts_tenant_created_keyset
    ON accounts (tenant_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_contacts_tenant_created_keyset
    ON contacts (tenant_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_contacts_tenant_account_keyset
    ON contacts (tenant_id, account_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_leads_tenant_created_keyset
    ON leads (tenant_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_leads_tenant_status_keyset
    ON leads (tenant_id, status, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_opportunities_tenant_created_keyset
    ON opportunities (tenant_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_opportunities_tenant_stage_keyset
    ON opportunities (tenant_id, stage, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_opportunities_tenant_account_keyset
    ON opportunities (tenant_id, account_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_opportunities_tenant_stage_account_keyset
    ON opportunities (tenant_id, stage, account_id, created_at DESC, id DESC) WHERE deleted_at IS NULL;

-- Replace broad Phase 2 indexes: the keyset tie-breaker is id DESC, and deleted rows are not read.
DROP INDEX idx_accounts_tenant_active;
DROP INDEX idx_contacts_tenant_active;
DROP INDEX idx_contacts_tenant_account;
DROP INDEX idx_leads_tenant_status;
DROP INDEX idx_opportunities_tenant_stage;
DROP INDEX idx_opportunities_tenant_account;
