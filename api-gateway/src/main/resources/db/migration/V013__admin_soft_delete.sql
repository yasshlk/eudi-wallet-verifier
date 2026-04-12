-- V013: Soft delete for tenants + last_used_at for API keys
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;
ALTER TABLE api_keys ADD COLUMN IF NOT EXISTS last_used_at TIMESTAMPTZ;
CREATE INDEX idx_tenants_active ON tenants(deleted_at) WHERE deleted_at IS NULL;
