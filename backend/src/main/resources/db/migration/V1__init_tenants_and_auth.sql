-- Phase 1: Core multi-tenant identity tables (tenants, users, refresh_tokens)

CREATE TABLE tenants (
    id          UUID PRIMARY KEY,
    name        VARCHAR(150) NOT NULL,
    slug        VARCHAR(80)  NOT NULL UNIQUE,
    plan_tier   VARCHAR(32)  NOT NULL DEFAULT 'FREE',
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE users (
    id            UUID PRIMARY KEY,
    tenant_id     UUID         NOT NULL REFERENCES tenants(id),
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    role          VARCHAR(32)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_users_tenant_email UNIQUE (tenant_id, email),
    CONSTRAINT chk_users_role CHECK (role IN ('TENANT_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'READ_ONLY'))
);

CREATE INDEX idx_users_tenant_id ON users (tenant_id);
CREATE INDEX idx_users_tenant_role ON users (tenant_id, role);

CREATE TABLE refresh_tokens (
    id                   UUID PRIMARY KEY,
    tenant_id            UUID         NOT NULL REFERENCES tenants(id),
    user_id              UUID         NOT NULL REFERENCES users(id),
    token_hash           VARCHAR(128) NOT NULL UNIQUE,
    expires_at           TIMESTAMPTZ  NOT NULL,
    revoked_at           TIMESTAMPTZ,
    replaced_by_token_id UUID REFERENCES refresh_tokens(id),
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_user_active ON refresh_tokens (user_id, revoked_at);
CREATE INDEX idx_refresh_tokens_tenant_exp ON refresh_tokens (tenant_id, expires_at);

-- Grant DML privileges to non-superuser runtime role when present (local Docker / prod).
-- Guarded so Testcontainers using default postgres role succeeds without extra init scripts.
DO
$$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tenantly_app') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON tenants, users, refresh_tokens TO tenantly_app;
    END IF;
END
$$;
