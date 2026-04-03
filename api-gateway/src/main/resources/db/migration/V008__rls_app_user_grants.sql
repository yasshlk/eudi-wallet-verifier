-- V008: Grant permissions to application DB user (eudi_app)
-- This assumes the eudi_app role has been created by the DBA.
-- Audit log: INSERT + SELECT only (no UPDATE, no DELETE — append-only)

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'eudi_app') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON tenants TO eudi_app;
        GRANT SELECT, INSERT, UPDATE, DELETE ON api_keys TO eudi_app;
        GRANT SELECT, INSERT, UPDATE, DELETE ON verification_sessions TO eudi_app;
        GRANT SELECT, INSERT, UPDATE, DELETE ON verification_results TO eudi_app;
        GRANT SELECT, INSERT ON audit_log TO eudi_app;  -- NO UPDATE, NO DELETE
        GRANT SELECT, INSERT, UPDATE, DELETE ON webhook_deliveries TO eudi_app;
        GRANT SELECT, INSERT, UPDATE ON quota_counters TO eudi_app;
        GRANT USAGE, SELECT ON SEQUENCE audit_log_id_seq TO eudi_app;
    END IF;
END $$;
