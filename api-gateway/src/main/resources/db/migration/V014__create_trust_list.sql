-- V014: Trust list table — persists entries loaded from EU LOTL (List Of Trusted Lists)
-- Each row represents a trusted issuer DID derived from a TSP in the ETSI LOTL XML.
-- Raw personal data must never be stored here (RGPD privacy-by-design).
CREATE TABLE IF NOT EXISTS trust_list (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    did              TEXT        NOT NULL UNIQUE,
    cert_hash_sha256 TEXT,
    tsp_name         TEXT,
    country_code     CHAR(2),
    service_type     TEXT,
    status           TEXT        NOT NULL DEFAULT 'active',
    valid_from       TIMESTAMPTZ,
    valid_until      TIMESTAMPTZ,
    source_url       TEXT,
    loaded_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_trust_list_did    ON trust_list(did);
CREATE INDEX IF NOT EXISTS idx_trust_list_status ON trust_list(status);
