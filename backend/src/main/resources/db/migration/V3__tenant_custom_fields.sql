-- Custom field values live beside each record so common reads need no EAV joins.
ALTER TABLE accounts ADD COLUMN custom_fields JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE contacts ADD COLUMN custom_fields JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE leads ADD COLUMN custom_fields JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE opportunities ADD COLUMN custom_fields JSONB NOT NULL DEFAULT '{}'::jsonb;

-- jsonb_path_ops is compact and targets the containment operator used by custom-field filters.
CREATE INDEX idx_accounts_custom_fields ON accounts USING GIN (custom_fields jsonb_path_ops) WHERE deleted_at IS NULL;
CREATE INDEX idx_contacts_custom_fields ON contacts USING GIN (custom_fields jsonb_path_ops) WHERE deleted_at IS NULL;
CREATE INDEX idx_leads_custom_fields ON leads USING GIN (custom_fields jsonb_path_ops) WHERE deleted_at IS NULL;
CREATE INDEX idx_opportunities_custom_fields ON opportunities USING GIN (custom_fields jsonb_path_ops) WHERE deleted_at IS NULL;

CREATE TABLE custom_field_definitions (
    id               UUID PRIMARY KEY,
    tenant_id        UUID NOT NULL REFERENCES tenants(id),
    owner_id         UUID NOT NULL REFERENCES users(id),
    object_type      VARCHAR(32) NOT NULL CHECK (object_type IN ('ACCOUNT', 'CONTACT', 'LEAD', 'OPPORTUNITY')),
    field_key        VARCHAR(64) NOT NULL CHECK (field_key ~ '^[a-z][a-z0-9_]{0,63}$'),
    label            VARCHAR(120) NOT NULL,
    field_type       VARCHAR(16) NOT NULL CHECK (field_type IN ('TEXT', 'NUMBER', 'DATE', 'BOOLEAN', 'PICKLIST')),
    required         BOOLEAN NOT NULL DEFAULT FALSE,
    picklist_options JSONB NOT NULL DEFAULT '[]'::jsonb,
    validation_rules JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by       UUID NOT NULL,
    deleted_at       TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_custom_fields_tenant_object_key
    ON custom_field_definitions (tenant_id, object_type, field_key)
    WHERE deleted_at IS NULL;
CREATE INDEX idx_custom_fields_tenant_object_active
    ON custom_field_definitions (tenant_id, object_type, created_at, id)
    WHERE deleted_at IS NULL;

ALTER TABLE custom_field_definitions ENABLE ROW LEVEL SECURITY;
ALTER TABLE custom_field_definitions FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_custom_field_definitions ON custom_field_definitions
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

DO
$$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tenantly_app') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON custom_field_definitions TO tenantly_app;
    END IF;
END
$$;
