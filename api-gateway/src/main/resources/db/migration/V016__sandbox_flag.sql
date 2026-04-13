-- EUDI Wallet Verifier — Sandbox Mode
-- V016: Add environment flag to api_keys and verification_sessions

ALTER TABLE api_keys ADD COLUMN IF NOT EXISTS environment VARCHAR(20)
    NOT NULL DEFAULT 'PRODUCTION'
    CHECK (environment IN ('PRODUCTION','SANDBOX'));

ALTER TABLE verification_sessions ADD COLUMN IF NOT EXISTS environment VARCHAR(20)
    NOT NULL DEFAULT 'PRODUCTION';

CREATE INDEX IF NOT EXISTS idx_vs_environment ON verification_sessions(environment);

COMMENT ON COLUMN api_keys.environment IS
    'PRODUCTION = live traffic; SANDBOX = test verifications that never consume quota';
COMMENT ON COLUMN verification_sessions.environment IS
    'Mirrors the api_key environment at session creation time. Indexed for analytics.';
