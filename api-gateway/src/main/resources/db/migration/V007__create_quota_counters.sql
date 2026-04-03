-- V007: Monthly quota counters (Postgres mirror of Redis state)
-- Redis is the source of truth for live counting.
-- This table is synced every 5 minutes for durability and billing.

CREATE TABLE quota_counters (
    tenant_id    UUID         NOT NULL REFERENCES tenants(id),
    year_month   CHAR(7)      NOT NULL,  -- 'YYYY-MM'
    count        BIGINT       NOT NULL DEFAULT 0,
    last_synced  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, year_month)
);

COMMENT ON TABLE quota_counters IS
    'Persistent mirror of Redis quota:{tenant_id}:{YYYY}:{MM}. Synced every 5 minutes.';
COMMENT ON COLUMN quota_counters.year_month IS 'Format: YYYY-MM (e.g. 2026-04)';
