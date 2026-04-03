-- V006: Webhook delivery tracking
-- Tracks all delivery attempts including retries

CREATE TABLE webhook_deliveries (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      UUID         NOT NULL REFERENCES tenants(id),
    session_id     UUID         NOT NULL REFERENCES verification_sessions(id),
    endpoint_url   TEXT         NOT NULL,
    payload_hash   CHAR(64)     NOT NULL,  -- SHA-256 of the delivered payload
    attempt_number SMALLINT     NOT NULL DEFAULT 1,
    http_status    SMALLINT,
    delivered_at   TIMESTAMPTZ,
    next_retry_at  TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_wd_tenant ON webhook_deliveries(tenant_id);
CREATE INDEX idx_wd_session ON webhook_deliveries(session_id);
CREATE INDEX idx_wd_retry ON webhook_deliveries(next_retry_at)
    WHERE http_status IS NULL OR http_status >= 400;

COMMENT ON COLUMN webhook_deliveries.payload_hash IS
    'SHA-256 of the JSON payload — used for idempotency checking on retry';
