-- V012: Daily usage snapshots for dashboard charts
CREATE TABLE usage_snapshots (
  id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id   UUID NOT NULL REFERENCES tenants(id),
  year        INTEGER NOT NULL,
  month       INTEGER NOT NULL,
  day         INTEGER NOT NULL,
  call_count  INTEGER NOT NULL DEFAULT 0,
  cost_cents  INTEGER NOT NULL DEFAULT 0,
  captured_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(tenant_id, year, month, day)
);
CREATE INDEX idx_usage_tenant_period ON usage_snapshots(tenant_id, year, month);
ALTER TABLE usage_snapshots ENABLE ROW LEVEL SECURITY;
CREATE POLICY usage_tenant_isolation ON usage_snapshots
  USING (tenant_id::text = current_setting('app.current_tenant_id', true));
GRANT SELECT, INSERT, UPDATE ON usage_snapshots TO eudi_app;
