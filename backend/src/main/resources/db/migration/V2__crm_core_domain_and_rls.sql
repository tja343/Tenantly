-- Phase 2: Core CRM domain tables and PostgreSQL Row-Level Security (RLS)

CREATE TABLE accounts (
    id              UUID PRIMARY KEY,
    tenant_id       UUID           NOT NULL REFERENCES tenants(id),
    owner_id        UUID           NOT NULL REFERENCES users(id),
    name            VARCHAR(200)   NOT NULL,
    industry        VARCHAR(100),
    website         VARCHAR(255),
    phone           VARCHAR(50),
    annual_revenue  NUMERIC(18, 2),
    employee_count  INTEGER,
    billing_city    VARCHAR(100),
    billing_country VARCHAR(100),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    created_by      UUID           NOT NULL,
    deleted_at      TIMESTAMPTZ
);

CREATE INDEX idx_accounts_tenant_active ON accounts (tenant_id, deleted_at, created_at DESC, id);
CREATE INDEX idx_accounts_tenant_owner ON accounts (tenant_id, owner_id) WHERE deleted_at IS NULL;

CREATE TABLE contacts (
    id          UUID PRIMARY KEY,
    tenant_id   UUID         NOT NULL REFERENCES tenants(id),
    account_id  UUID REFERENCES accounts(id),
    owner_id    UUID         NOT NULL REFERENCES users(id),
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    email       VARCHAR(255),
    phone       VARCHAR(50),
    title       VARCHAR(120),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by  UUID         NOT NULL,
    deleted_at  TIMESTAMPTZ
);

CREATE INDEX idx_contacts_tenant_active ON contacts (tenant_id, deleted_at, created_at DESC, id);
CREATE INDEX idx_contacts_tenant_account ON contacts (tenant_id, account_id) WHERE deleted_at IS NULL;

CREATE TABLE opportunities (
    id                 UUID PRIMARY KEY,
    tenant_id          UUID           NOT NULL REFERENCES tenants(id),
    account_id         UUID           NOT NULL REFERENCES accounts(id),
    primary_contact_id UUID REFERENCES contacts(id),
    owner_id           UUID           NOT NULL REFERENCES users(id),
    name               VARCHAR(200)   NOT NULL,
    stage              VARCHAR(32)    NOT NULL DEFAULT 'PROSPECTING',
    amount             NUMERIC(18, 2),
    probability        INTEGER        NOT NULL DEFAULT 10,
    close_date         DATE,
    description        TEXT,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    created_by         UUID           NOT NULL,
    deleted_at         TIMESTAMPTZ,
    CONSTRAINT chk_opportunities_stage CHECK (
        stage IN ('PROSPECTING', 'QUALIFICATION', 'PROPOSAL', 'NEGOTIATION', 'CLOSED_WON', 'CLOSED_LOST')
    ),
    CONSTRAINT chk_opportunities_prob CHECK (probability BETWEEN 0 AND 100)
);

CREATE INDEX idx_opportunities_tenant_stage ON opportunities (tenant_id, stage, deleted_at, created_at DESC, id);
CREATE INDEX idx_opportunities_tenant_account ON opportunities (tenant_id, account_id) WHERE deleted_at IS NULL;

CREATE TABLE leads (
    id                       UUID PRIMARY KEY,
    tenant_id                UUID         NOT NULL REFERENCES tenants(id),
    owner_id                 UUID         NOT NULL REFERENCES users(id),
    first_name               VARCHAR(100) NOT NULL,
    last_name                VARCHAR(100) NOT NULL,
    email                    VARCHAR(255),
    phone                    VARCHAR(50),
    company                  VARCHAR(200) NOT NULL,
    title                    VARCHAR(120),
    source                   VARCHAR(80),
    status                   VARCHAR(32)  NOT NULL DEFAULT 'NEW',
    converted_account_id     UUID REFERENCES accounts(id),
    converted_contact_id     UUID REFERENCES contacts(id),
    converted_opportunity_id UUID REFERENCES opportunities(id),
    converted_at             TIMESTAMPTZ,
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by               UUID         NOT NULL,
    deleted_at               TIMESTAMPTZ,
    CONSTRAINT chk_leads_status CHECK (
        status IN ('NEW', 'CONTACTED', 'QUALIFIED', 'UNQUALIFIED', 'CONVERTED')
    )
);

CREATE INDEX idx_leads_tenant_status ON leads (tenant_id, status, deleted_at, created_at DESC, id);

CREATE TABLE activities (
    id            UUID PRIMARY KEY,
    tenant_id     UUID         NOT NULL REFERENCES tenants(id),
    owner_id      UUID         NOT NULL REFERENCES users(id),
    entity_type   VARCHAR(32)  NOT NULL,
    entity_id     UUID         NOT NULL,
    activity_type VARCHAR(32)  NOT NULL,
    subject       VARCHAR(200) NOT NULL,
    body          TEXT,
    occurred_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by    UUID         NOT NULL,
    deleted_at    TIMESTAMPTZ,
    CONSTRAINT chk_activities_entity_type CHECK (entity_type IN ('ACCOUNT', 'CONTACT', 'LEAD', 'OPPORTUNITY')),
    CONSTRAINT chk_activities_type CHECK (activity_type IN ('NOTE', 'CALL', 'EMAIL', 'MEETING', 'TASK'))
);

CREATE INDEX idx_activities_tenant_entity ON activities (tenant_id, entity_type, entity_id, occurred_at DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE audit_logs (
    id          UUID PRIMARY KEY,
    tenant_id   UUID        NOT NULL REFERENCES tenants(id),
    actor_id    UUID        NOT NULL,
    entity_type VARCHAR(32) NOT NULL,
    entity_id   UUID        NOT NULL,
    action      VARCHAR(32) NOT NULL,
    details     TEXT        NOT NULL DEFAULT '{}',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_tenant_entity ON audit_logs (tenant_id, entity_type, entity_id, created_at DESC);

-- Defense-in-depth Layer 2: PostgreSQL Row-Level Security (RLS)
-- Fails closed when app.current_tenant_id is unset or empty.
ALTER TABLE accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE accounts FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_accounts ON accounts
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

ALTER TABLE contacts ENABLE ROW LEVEL SECURITY;
ALTER TABLE contacts FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_contacts ON contacts
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

ALTER TABLE opportunities ENABLE ROW LEVEL SECURITY;
ALTER TABLE opportunities FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_opportunities ON opportunities
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

ALTER TABLE leads ENABLE ROW LEVEL SECURITY;
ALTER TABLE leads FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_leads ON leads
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

ALTER TABLE activities ENABLE ROW LEVEL SECURITY;
ALTER TABLE activities FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_activities ON activities
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_audit_logs ON audit_logs
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

DO
$$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tenantly_app') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON
            accounts, contacts, opportunities, leads, activities, audit_logs
            TO tenantly_app;
    END IF;
END
$$;
