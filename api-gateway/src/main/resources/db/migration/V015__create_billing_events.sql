-- EUDI Wallet Verifier — Billing Events
-- V015: Create billing_events table for per-tenant audit trail of chargeable actions

CREATE TABLE IF NOT EXISTS billing_events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    event_type      TEXT NOT NULL,  -- 'verification', 'quota_exceeded', 'overage', 'payment_failed'
    stripe_event_id TEXT UNIQUE,
    amount_cents    INTEGER,
    currency        CHAR(3) DEFAULT 'EUR',
    metadata        JSONB DEFAULT '{}',
    occurred_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_billing_events_tenant ON billing_events(tenant_id, occurred_at DESC);

ALTER TABLE billing_events ENABLE ROW LEVEL SECURITY;

CREATE POLICY billing_events_tenant_isolation ON billing_events
    USING (tenant_id = current_setting('app.current_tenant_id', true)::uuid);

COMMENT ON TABLE billing_events IS 'Per-tenant billing event log — one row per chargeable action';
COMMENT ON COLUMN billing_events.event_type IS 'verification | quota_exceeded | overage | payment_failed';
COMMENT ON COLUMN billing_events.stripe_event_id IS 'Stripe event ID for dedup — UNIQUE constraint prevents double-processing';
