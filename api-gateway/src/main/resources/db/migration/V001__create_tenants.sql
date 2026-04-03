-- EUDI Wallet Verifier — Tenant Registry
-- V001: Create tenants table

CREATE TABLE tenants (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug          VARCHAR(63)  UNIQUE NOT NULL,
    name          VARCHAR(255) NOT NULL,
    plan          VARCHAR(32)  NOT NULL DEFAULT 'starter',
    monthly_quota INTEGER      NOT NULL DEFAULT 1000,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    suspended_at  TIMESTAMPTZ
);

COMMENT ON TABLE tenants IS 'Tenant registry — one row per paying customer';
COMMENT ON COLUMN tenants.plan IS 'starter | growth | scale | enterprise';
COMMENT ON COLUMN tenants.monthly_quota IS 'Maximum verifications per calendar month';
