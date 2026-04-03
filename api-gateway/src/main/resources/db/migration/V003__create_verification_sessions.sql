-- V003: Verification sessions
-- Tracks the OpenID4VP request lifecycle (pending → completed/expired)

CREATE TABLE verification_sessions (
    id                      UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id               UUID         NOT NULL REFERENCES tenants(id),
    nonce                   CHAR(43)     NOT NULL UNIQUE,  -- base64url(32 random bytes)
    state                   VARCHAR(32)  NOT NULL DEFAULT 'pending',
    presentation_definition JSONB        NOT NULL,
    expires_at              TIMESTAMPTZ  NOT NULL,         -- now() + 5 minutes
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at            TIMESTAMPTZ
);

-- RLS: tenants can only see their own sessions
ALTER TABLE verification_sessions ENABLE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation_sessions ON verification_sessions
    USING (tenant_id = current_setting('app.current_tenant_id')::UUID);

-- Cleanup index — pg_cron deletes expired sessions every 5 minutes
CREATE INDEX idx_vs_expires ON verification_sessions(expires_at)
    WHERE state = 'pending';

COMMENT ON COLUMN verification_sessions.nonce IS 'base64url-encoded 32 random bytes — one-time use';
COMMENT ON COLUMN verification_sessions.state IS 'pending | completed | expired | cancelled';
