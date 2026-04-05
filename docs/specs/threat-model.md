# EUDI Wallet Verifier — Threat Model

> Produced by: Security Analyst Agent
> Date: 2026-04-05
> Status: Phase 1 Baseline — Approved
> Framework: STRIDE

---

## 1. Assets

| Asset | Sensitivity | Location |
|-------|------------|----------|
| VP token (raw) | CRITICAL — PII | In-flight only — never persisted |
| Disclosed claims | HIGH — PII subset | `verification_results.disclosed_claims` (JSONB) |
| API keys | CRITICAL | `api_keys.key_hash` (SHA-256 only) |
| Tenant data | HIGH | `tenants`, `verification_sessions` (RLS) |
| Audit log | HIGH — legal evidence | `audit_log` (append-only) |
| Webhook secret | HIGH | Tenant config — not stored in current schema |
| JAR signing key | CRITICAL | Keystore (Phase 2) |

---

## 2. Trust Boundaries

```
[Internet / Untrusted]
        │
   ┌────┴────────────────────────────────────────────────┐
   │  TLS termination (Nginx/ALB)                        │
   │         │                                            │
   │  [api-gateway — Trusted Process]                    │
   │         │                    │                       │
   │  [PostgreSQL — Trusted]  [Redis — Trusted]          │
   └─────────────────────────────────────────────────────┘
        │
   [EU Wallet — Partially Trusted: protocol-compliant but untrusted issuer claims]
        │
   [Tenant webhook endpoint — Untrusted]
```

---

## 3. Threat Catalog

### T-001 — VP Token Forgery (TAMPERING)

**Description:** Attacker crafts a fake VP token with valid-looking claims but forged signature.

**Attack vectors:**
- Use `alg:none` to bypass signature verification
- Use RS256 with attacker-controlled key (confused deputy)
- Use expired token with manipulated `exp` claim

**Controls:**
- `SdJwtVpHandler`: explicit algorithm allowlist `Set.of(ES256, ES384)` — checked BEFORE signature verification
- `alg:none` rejected at algorithm check step
- RS256 rejected at algorithm check step
- `exp` claim verified against `Instant.now()`
- Test gate: `JwsAlgorithmAllowlistTest` (Phase Gate 4)

**Residual risk:** LOW — multi-layer: algo → signature → expiry → trust

---

### T-002 — Nonce Replay Attack (TAMPERING / REPUDIATION)

**Description:** Attacker replays a previously captured VP token using the same nonce.

**Attack vectors:**
- Intercept a valid VP token in transit
- Re-POST the same `vp_token` to `/wallet/response` after the original flow completed

**Controls:**
- `verification_sessions.nonce` is `UNIQUE` — second use of same nonce fails at DB constraint
- Session state machine: `pending → completed` — completed sessions reject further wallet responses
- Nonce is `base64url(32 random bytes)` — 256 bits of entropy, brute-force infeasible

**Residual risk:** LOW

---

### T-003 — Cross-Tenant Data Access (INFORMATION DISCLOSURE)

**Description:** Tenant A uses their valid API key to access transactions or results belonging to Tenant B.

**Attack vectors:**
- Guess or enumerate Tenant B's `transaction_id` (UUID — not guessable)
- Modify `X-API-Key` to swap tenants
- SQL injection in transaction lookup query

**Controls:**
- PostgreSQL RLS on `verification_sessions` and `verification_results` — query returns empty, not error, for cross-tenant access
- `SET LOCAL app.current_tenant_id` per transaction — scoped to DB transaction, reset on commit
- All queries parameterized (JPA/Hibernate) — no SQL injection surface
- HTTP 404 returned for cross-tenant access — no existence confirmation

**Residual risk:** LOW
**Test gate:** `TenantIsolationTest` (Phase Gate 2)

---

### T-004 — Webhook SSRF (SERVER-SIDE REQUEST FORGERY)

**Description:** Attacker registers a webhook URL pointing to an internal service (cloud metadata, internal API, database).

**Attack vectors:**
- Direct IP: `https://169.254.169.254/latest/meta-data/iam/security-credentials/`
- RFC 1918: `https://10.0.0.1/admin`
- DNS rebinding: register `https://attacker.com` (resolves to valid IP), later change DNS to `169.254.169.254`

**Controls:**
- `WebhookUrlValidator`: regex blocklist for 10.x, 172.16-31.x, 192.168.x, 127.x, 169.254.x
- Fail-closed: unknown hostname throws `SsrfBlockedException` (no delivery)
- HTTPS-only: non-HTTPS schemes rejected
- Validated at registration AND at every delivery attempt (DNS rebinding protection)
- Test gate: `WebhookSsrfBlocklistTest` + `WebhookDnsRebindingTest` (Phase Gate 3)

**Residual risk:** LOW–MEDIUM
**Phase 2 improvement:** Injectable DNS resolver seam + mock DNS rebinding test

---

### T-005 — API Key Timing Oracle (INFORMATION DISCLOSURE)

**Description:** Attacker probes the authentication endpoint with many keys, measuring response time to determine whether a prefix is valid.

**Attack vectors:**
- Send 10,000 requests with varying `sk_live_XXXXXXXX` prefixes
- Measure response time differences to identify valid key prefixes

**Controls:**
- `ApiKeyResolver.sha256Hex()`: SHA-256 hash computed regardless of validity — constant-time path
- `MessageDigest.isEqual()` for hash comparison — constant-time comparison
- Bucket4j rate limiting: 10 req/s per tenant, 100 req/min

**Residual risk:** LOW

---

### T-006 — Audit Log Tampering (REPUDIATION)

**Description:** Attacker or insider deletes or modifies audit log entries to cover tracks.

**Attack vectors:**
- `DELETE FROM audit_log WHERE ...`
- `UPDATE audit_log SET event_type = 'something_else' WHERE ...`

**Controls:**
- `eudi_app` DB role: `GRANT INSERT, SELECT ON audit_log` — no `UPDATE`, no `DELETE`
- `hmac_sig = HMAC-SHA256(row_data, audit_secret_key)` — modification detectable offline
- `payload_hash = SHA-256(event_payload)` — payload integrity check

**Residual risk:** LOW (requires DBA-level DB access to tamper)

---

### T-007 — Quota Bypass (ELEVATION OF PRIVILEGE)

**Description:** Tenant exhausts their quota by manipulating the Redis counter or race-conditioning the check-then-increment.

**Attack vectors:**
- Rapid concurrent requests hitting the check-before-increment window
- Redis key deletion to reset quota counter

**Controls:**
- `redis.opsForValue().increment(key)` — atomic INCR (no TOCTOU between check and increment)
- Quota synced to Postgres every 5 min — Redis value is source of truth; Postgres is backup
- Note: Check (`GET`) + increment (`INCR`) are two operations — there is a small TOCTOU window

**Residual risk:** MEDIUM
**Phase 2 improvement:** Replace GET+INCR with Lua script for atomic check-and-increment

---

### T-008 — Webhook Payload Tampering / Replay (TAMPERING)

**Description:** Attacker intercepts a webhook delivery and replays it to the tenant's endpoint, or modifies the payload.

**Attack vectors:**
- Replay a previously observed webhook POST
- MITM between verifier and tenant endpoint

**Controls:**
- `X-EUDI-Signature: t={timestamp},v1={hmac}` — HMAC-SHA256 signed
- Tenant verifies signature using shared `webhook_secret`
- Replay protection: `|now - t| > 300 seconds` → reject
- `payload_hash` stored in `webhook_deliveries` for idempotency

**Residual risk:** LOW (tenant must implement signature verification)

---

### T-009 — VP Token PII Data Leak (INFORMATION DISCLOSURE)

**Description:** Raw VP token (containing full citizen identity data) is written to logs, stored in DB, or included in error responses.

**Attack vectors:**
- Logging framework captures request body including `vp_token`
- Exception handler serializes exception message containing token fragment
- DB migration accidentally adds `vp_token TEXT` column

**Controls:**
- `VerificationResult` only stores `DisclosedClaims{credential_type, issuer, claims{}}` — no raw token field
- `verification_results.disclosed_claims JSONB` — schema enforces no raw token column
- Flyway migrations are the only way to change schema — reviewed by architect
- Log sanitization: `vp_token` fields must not appear in structured logs (manual review gate)

**Residual risk:** MEDIUM — log scrubbing not yet automated
**Phase 2 improvement:** Logback filter to redact `vp_token` from log output

---

## 4. Security Controls Matrix

| Control | STRIDE Category | Status | Test |
|---------|----------------|--------|------|
| JWS algorithm allowlist (ES256/ES384) | T | ✅ Implemented | `JwsAlgorithmAllowlistTest` |
| Nonce uniqueness (DB UNIQUE) | T, R | ✅ Implemented (schema) | Phase 2 integration test |
| Row Level Security (tenant isolation) | I | ✅ Implemented | `TenantIsolationTest` |
| Webhook SSRF blocklist | S | ✅ Implemented | `WebhookSsrfBlocklistTest` |
| DNS-rebinding protection | S | ✅ Test coverage | `WebhookDnsRebindingTest` |
| API key SHA-256 hashing | I | ✅ Implemented | Unit test |
| Audit log append-only | R | ✅ Implemented (DB grants) | Manual |
| HMAC-SHA256 audit row integrity | R | ✅ Implemented | Manual |
| Webhook HMAC-SHA256 signing | T | ✅ Implemented | `WebhookDeliveryServiceTest` |
| Raw VP token never persisted | I | ✅ Implemented (schema) | Code review |
| Bucket4j rate limiting | D | ✅ Configured | Load test (Phase 2) |
| TOCTOU quota race (Lua script) | E | ⚠️ Partial | Phase 2 |
| Log redaction for vp_token | I | ❌ Not implemented | Phase 2 |
| DNS resolver injection (rebinding) | S | ❌ Not implemented | Phase 2 |
| JAR signing key management | T | ❌ Phase 2 | Phase 2 |

Legend: T=Tampering, I=Information Disclosure, S=SSRF, D=Denial of Service, E=Elevation, R=Repudiation

---

## 5. Compliance Notes

### RGPD / GDPR

- **Art. 25 (Privacy by Design):** Raw VP tokens never stored. `disclosed_claims` stores minimum necessary attributes only.
- **Art. 5(1)(c) (Data Minimization):** Verification result stores `{credential_type, issuer, claims{}}` — not a copy of the full credential.
- **Art. 30 (Records of Processing):** `audit_log` provides the processing record with HMAC integrity.
- **Art. 17 (Right to Erasure):** `verification_results` can be deleted per tenant request. `audit_log` entries are retained per legal obligation.

### eIDAS 2.0 / ARF

- OpenID4VP 1.0 protocol compliance: `direct_post` and `direct_post.jwt` response modes
- SD-JWT VC: `draft-ietf-oauth-sd-jwt-vc` format, ES256/ES384 only
- ISO 18013-5: CBOR + COSE_Sign1, namespace item extraction
- DCQL query format for credential requests

---

## 6. Phase 2 Security Backlog

| Item | Priority | Owner |
|------|----------|-------|
| Atomic Redis Lua script for quota check+increment | HIGH | api-gateway-dev |
| Logback filter to redact `vp_token` from logs | HIGH | api-gateway-dev |
| Injectable DNS resolver seam for DNS-rebinding test | MEDIUM | api-gateway-dev |
| JAR signing key rotation procedure | HIGH | security-analyst |
| PASSI pentest scope definition | MEDIUM | security-analyst |
| COSE_Sign1 mDoc signature verification (production) | CRITICAL | core-verifier-dev |
| Trusted List revocation check (OCSP/CRL) | HIGH | core-verifier-dev |
