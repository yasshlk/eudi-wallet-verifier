-- V002: API keys table
-- SHA-256 hashed — plaintext is NEVER stored

CREATE TABLE api_keys (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    key_hash    CHAR(64)     NOT NULL UNIQUE,  -- SHA-256 hex of the raw key
    key_prefix  VARCHAR(8)   NOT NULL,         -- First 8 chars for display in dashboard
    label       VARCHAR(128),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    revoked_at  TIMESTAMPTZ
);

CREATE INDEX idx_api_keys_tenant ON api_keys(tenant_id);
CREATE INDEX idx_api_keys_hash ON api_keys(key_hash) WHERE revoked_at IS NULL;

COMMENT ON COLUMN api_keys.key_hash IS 'SHA-256 hex of the raw API key — never store plaintext';
COMMENT ON COLUMN api_keys.key_prefix IS 'First 8 chars of the raw key — for display only';
