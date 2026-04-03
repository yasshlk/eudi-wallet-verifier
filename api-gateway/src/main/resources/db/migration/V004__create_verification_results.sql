-- V004: Verification results
-- PRIVACY CONSTRAINT: raw VP tokens are NEVER stored — only disclosed claim values

CREATE TABLE verification_results (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id       UUID         NOT NULL REFERENCES verification_sessions(id),
    tenant_id        UUID         NOT NULL REFERENCES tenants(id),
    verified         BOOLEAN      NOT NULL,
    failure_reason   VARCHAR(64),
    disclosed_claims JSONB,       -- {credential_type, issuer, claims{}} — never raw VP
    issuer_did       TEXT,
    credential_type  VARCHAR(128),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

ALTER TABLE verification_results ENABLE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation_results ON verification_results
    USING (tenant_id = current_setting('app.current_tenant_id')::UUID);

CREATE INDEX idx_vr_tenant_created ON verification_results(tenant_id, created_at DESC);
CREATE INDEX idx_vr_session ON verification_results(session_id);

COMMENT ON COLUMN verification_results.disclosed_claims IS
    'Shape: {credential_type, issuer, claims{}} — RGPD minimisation — no raw VP ever stored';
COMMENT ON COLUMN verification_results.failure_reason IS
    'CREDENTIAL_EXPIRED | CREDENTIAL_REVOKED | ISSUER_NOT_TRUSTED | SIGNATURE_INVALID | NONCE_REPLAY | MISSING_ATTRIBUTES | SESSION_TIMEOUT';
