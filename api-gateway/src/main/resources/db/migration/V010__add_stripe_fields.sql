-- V010: Add Stripe billing fields to tenants
ALTER TABLE tenants
  ADD COLUMN IF NOT EXISTS stripe_customer_id    VARCHAR(64),
  ADD COLUMN IF NOT EXISTS stripe_subscription_id VARCHAR(64),
  ADD COLUMN IF NOT EXISTS stripe_price_id        VARCHAR(64),
  ADD COLUMN IF NOT EXISTS plan_name              VARCHAR(32) NOT NULL DEFAULT 'starter',
  ADD COLUMN IF NOT EXISTS email                  VARCHAR(255),
  ADD COLUMN IF NOT EXISTS suspended_reason       VARCHAR(128);

-- suspended_at already exists in V001 — only add if missing
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'tenants' AND column_name = 'suspended_at'
    ) THEN
        ALTER TABLE tenants ADD COLUMN suspended_at TIMESTAMPTZ;
    END IF;
END$$;
