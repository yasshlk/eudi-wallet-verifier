-- V005: Append-only tamper-evident audit log
-- HMAC-SHA256(row_data, audit_key) ensures tampering is detectable
-- Application DB user has NO UPDATE/DELETE permissions on this table

CREATE TABLE audit_log (
    id           BIGSERIAL    PRIMARY KEY,
    tenant_id    UUID         NOT NULL REFERENCES tenants(id),
    session_id   UUID         REFERENCES verification_sessions(id),
    event_type   VARCHAR(64)  NOT NULL,
    actor        VARCHAR(128),
    ip_address   INET,
    payload_hash CHAR(64),    -- SHA-256 of the event payload
    hmac_sig     CHAR(64)     NOT NULL,  -- HMAC-SHA256(row_data, audit_key)
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- No UPDATE or DELETE — append-only enforced by DB permissions
-- GRANT INSERT, SELECT ON audit_log TO eudi_app;  (no UPDATE, no DELETE)

CREATE INDEX idx_audit_tenant_created ON audit_log(tenant_id, created_at DESC);
CREATE INDEX idx_audit_session ON audit_log(session_id);

COMMENT ON TABLE audit_log IS
    'Append-only tamper-evident audit log. App user has INSERT+SELECT only — no UPDATE/DELETE.';
COMMENT ON COLUMN audit_log.hmac_sig IS
    'HMAC-SHA256(concat of all row fields, audit_secret_key) — detects tampering';
