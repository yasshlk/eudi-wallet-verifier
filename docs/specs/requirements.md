# EUDI Wallet Verifier — Requirements Specification

> Produced by: Business Analyst Agent
> Date: 2026-04-05
> Status: Phase 1 Baseline — Approved
> Reference: eIDAS 2.0 (EU 2024/1183), ARF v1.x, OpenID4VP 1.0

---

## Scope

Acceptance criteria for the EUDI Wallet Verifier SaaS — a B2B REST API that allows
European businesses (Relying Parties) to verify eIDAS 2.0 wallet credentials without
implementing OpenID4VP, SD-JWT VC, or ISO 18013-5 mDoc themselves.

Audience: verifier operator (us), tenant (B2B customer), end-user (EU citizen with wallet).

---

## User Stories

### US-01 — Initialize a Verification Transaction

**As a** tenant developer,
**I want to** call `POST /ui/presentations` with a DCQL query and a nonce,
**So that** I receive a `transaction_id` and either an inline authorization request
(`by_value`) or a `request_uri` (`by_reference`) to present to the wallet.

**Acceptance criteria:**
- Request requires valid `X-API-Key` header; missing/invalid key returns HTTP 401
- `dcql_query` and `nonce` are required; missing either returns HTTP 400 with `InitTransactionError`
- `jar_mode` defaults to `by_value` if not specified
- Response contains `transaction_id` in both body and `Transaction-Id` response header
- `by_reference` response includes `request_uri` + `request_uri_method` (`get` | `post` | `post_get`)
- Transaction expires after 5 minutes if wallet never responds
- Each call increments the tenant's monthly quota counter in Redis

---

### US-02 — Initialize a Verification Transaction v2 (Same-Device)

**As a** tenant developer building a same-device flow,
**I want to** call `POST /ui/presentations/v2`,
**So that** I receive both the transaction data and an `authorization_request_uri` deep link
to invoke the wallet app directly on the user's device.

**Acceptance criteria:**
- All US-01 criteria apply
- Response includes `Authorization-Request-Uri` header in addition to `Transaction-Id`
- `authorization_request_uri` starts with `openid4vp://`
- Response body is one of `TransactionByValueV2` or `TransactionByReferenceV2`

---

### US-03 — Retrieve Wallet Response

**As a** tenant developer,
**I want to** poll `GET /ui/presentations/{transactionId}`,
**So that** I can retrieve the verified credentials once the wallet has responded.

**Acceptance criteria:**
- Returns `VpTokenWalletResponse` (with `vp_token`) when wallet presented credentials
- Returns `ErrorWalletResponse` (with `error` + `error_description`) when wallet declined
- Returns HTTP 404 when `transactionId` is unknown or belongs to another tenant
- Returns HTTP 404 (not error body) when session is pending (wallet not yet responded)
- `response_code` query param supported for same-device flow validation
- A tenant can only retrieve transactions belonging to their own tenant (RLS enforced)

---

### US-04 — Retrieve Transaction Events

**As a** tenant developer debugging an integration,
**I want to** call `GET /ui/presentations/{transactionId}/events`,
**So that** I can inspect the event timeline of a transaction (initialized, wallet scanned, responded, expired).

**Acceptance criteria:**
- Returns `PresentationEvents` with `transaction_id`, `last_updated`, and ordered `events` list
- Each event has `type`, `timestamp`, and `actor` (`Verifier` | `Wallet` | `VerifierEndPoint`)
- HTTP 404 for unknown or cross-tenant transaction IDs
- Events are append-only; no event is ever deleted

---

### US-05 — Validate an ISO 18013-5 mDoc DeviceResponse

**As a** developer integrating mDoc (mobile driving licence),
**I want to** call `POST /utilities/validations/msoMdoc/deviceResponse` with a base64url-encoded DeviceResponse,
**So that** I can verify each contained mDoc Document without running the full OpenID4VP flow.

**Acceptance criteria:**
- Accepts `device_response` form param (base64url encoded)
- Accepts optional `issuer_chain` (PEM X.509) for custom issuer trust
- Returns `MsoMdocDocument[]` on success (one per valid document)
- Returns HTTP 400 with typed failure (`DecodingFailure` | `StatusFailure` | `DocumentValidationFailure` | `InvalidIssuerChainFailure`) on invalid input
- No `X-API-Key` required — utility endpoints are unauthenticated
- CBOR decoding uses ISO 18013-5 structure: `docType`, `issuerSigned.issuerAuth` (COSE_Sign1), `nameSpaces`

---

### US-06 — Validate an SD-JWT VC

**As a** developer integrating SD-JWT Verifiable Credentials,
**I want to** call `POST /utilities/validations/sdJwtVc` with an SD-JWT VC in compact serialization,
**So that** I receive the disclosed claim values after signature and trust verification.

**Acceptance criteria:**
- Accepts `sd_jwt_vc` + `nonce` form params; optional `issuer_chain`
- Returns disclosed claims map (`{claim_name: value}`) on success
- Rejects tokens with algorithms other than ES256 or ES384 (returns 400)
- Rejects expired tokens (returns 400 with `CredentialExpired` code)
- Rejects tokens from issuers not in the TrustedIssuerRegistry (returns 400 with `IssuerNotTrusted` code)
- Token format: `<Issuer-signed JWT>~<Disclosure 1>~...~[KB-JWT]`

---

### US-07 — Process an SD-JWT VC Payload (No Validation)

**As a** developer who has already validated trust externally,
**I want to** call `POST /utilities/process/sdJwtVc`,
**So that** I can decode the disclosures and receive the full claim payload without re-running trust checks.

**Acceptance criteria:**
- Accepts `sd_jwt_vc` form param only
- Returns disclosed claims map without signature or issuer trust verification
- Useful for debugging and offline processing scenarios

---

### US-08 — Multi-Tenant Isolation

**As a** verifier operator,
**I want to** guarantee that tenant A cannot read, write, or interfere with tenant B's data,
**So that** the SaaS can serve multiple competing clients on the same database.

**Acceptance criteria:**
- PostgreSQL Row Level Security (RLS) enabled on `verification_sessions` and `verification_results`
- RLS policy binds to `current_setting('app.current_tenant_id')` set per request
- `api_keys` table stores SHA-256 hash only — plaintext never persisted
- `ApiKeyResolver` uses constant-time comparison to prevent timing oracle attacks
- A request with an API key for tenant A that attempts to read a transaction owned by tenant B returns HTTP 404 (not 403, to avoid confirming existence)
- Revoked keys (`revoked_at IS NOT NULL`) return HTTP 401

---

### US-09 — Monthly Quota Enforcement

**As a** verifier operator,
**I want to** enforce per-tenant monthly verification limits,
**So that** tenants cannot exceed their contracted plan and billing is accurate.

**Acceptance criteria:**
- Quota counter stored in Redis under key `quota:{tenant_id}:{YYYY}:{MM}`
- `INCR` is atomic — no lost increments under concurrent load
- When count >= limit: return HTTP 429 (or throw `QuotaExceededException`) before processing
- Warning logged and metric emitted when count >= 80% of limit (`eudi.quota.warning` counter)
- Redis counter synced to `quota_counters` Postgres table every 5 minutes for durability
- Starter plan default: 1,000 verifications/month

---

## Non-Functional Requirements

| Requirement | Target | Verification |
|-------------|--------|-------------|
| API latency p95 | < 2 seconds (full verification flow) | k6 load test, 100 VUs, 10 min |
| Throughput | ≥ 10 req/s per tenant (rate limit default) | Bucket4j config |
| Availability | 99.9% monthly SLA | Prometheus uptime probe |
| Data minimization (RGPD Art. 25) | Raw VP tokens never persisted | DB audit, `disclosed_claims` column only |
| Audit immutability | `audit_log` append-only, tamper-detectable | `eudi_app` role: INSERT+SELECT only; HMAC-SHA256 per row |
| Session TTL | 5 minutes — expired sessions cleaned by `pg_cron` | `idx_vs_expires` index on `verification_sessions` |
| JWS algorithm allowlist | ES256/ES384 only | `JwsAlgorithmAllowlistTest` gate |
| Webhook SSRF protection | RFC1918 + loopback + link-local blocked | `WebhookSsrfBlocklistTest` + `WebhookDnsRebindingTest` |
| Test coverage | ≥ 80% line coverage on `verifier-core` | JaCoCo gate in CI |
| Schema migrations | Flyway only — no ad-hoc DDL | V001–V008 migration files |

---

## Out of Scope (Phase 1)

- Wallet issuance (OpenID4VCI) — verifier only
- Proximity flow (ISO 18013-5 BLE/NFC) — remote only
- Registration in Trusted Lists (ANSSI) — Phase 3
- Dashboard UI — Phase 2
- Kubernetes production deployment — Phase 2
