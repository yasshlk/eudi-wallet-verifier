# EUDI Wallet Verifier — Architecture Specification

> Produced by: Architect Agent
> Date: 2026-04-05
> Status: Phase 1 Baseline — Approved
> Stack: Java 21 / Maven / Spring Boot 3.4.1 / PostgreSQL 16 / Redis 7

---

## 1. System Overview

The EUDI Wallet Verifier is a multi-tenant B2B SaaS REST API. It abstracts the full
eIDAS 2.0 / OpenID4VP verification stack so that a Relying Party (bank, insurance,
e-commerce) can verify EU wallet credentials with a single API call.

### Deployment Model

```
Internet ──► [TLS Termination] ──► [api-gateway :8080]
                                          │
                              ┌───────────┼───────────┐
                              ▼           ▼           ▼
                         [verifier-core] [PostgreSQL] [Redis]
                         (in-process)    port 5432    port 6379
```

Everything runs in one JVM process (`api-gateway` embeds `verifier-core` as a Maven
dependency). No microservice split in Phase 1.

---

## 2. Module Structure

```
eudi-wallet/                    ← Maven parent reactor (BOM)
├── verifier-core/              ← Pure Java 21 library (zero Spring)
│   └── eu.eudi.verifier.core
│       ├── model/              ← Immutable value types (records)
│       ├── protocol/           ← VpTokenHandler<T>, VpTokenDispatcher, TrustedIssuerRegistry
│       ├── credential/         ← SdJwtVpHandler, MdocVpHandler
│       └── cache/              ← CaffeineTrustedIssuerRegistry
│
├── api-gateway/                ← Spring Boot 3.4.1 application
│   └── eu.eudi.verifier.gateway
│       ├── controller/         ← REST layer (PresentationController, UtilityController)
│       ├── model/              ← DTOs + enums (Commission OpenAPI spec compliant)
│       ├── service/            ← Business logic (PresentationService, QuotaService)
│       ├── security/           ← ApiKeyResolver, TenantContext
│       ├── webhook/            ← WebhookDeliveryService, WebhookUrlValidator
│       └── config/             ← OpenApiConfig, SwaggerProfileConfig, GlobalExceptionHandler
│
├── dashboard/                  ← React SPA (Phase 2 — stub pom.xml only)
├── infra/                      ← Docker Compose, Dockerfile, K8s manifests, supervisor
└── .github/workflows/ci.yml   ← GitHub Actions CI
```

### Module Dependency Rule

```
api-gateway ──depends on──► verifier-core
dashboard   ──depends on──► api-gateway (HTTP only, no Java dependency)
```

`verifier-core` has **zero Spring dependencies** — it is a pure Java library. This
ensures the cryptographic verification logic can be tested without any Spring context
and can be embedded in non-Spring projects if needed.

---

## 3. Request Lifecycle

### 3.1 Initialize Transaction

```
Client ──POST /ui/presentations──► PresentationController
                                         │
                                   validateApiKey (ApiKeyResolver)
                                         │
                                   checkAndIncrement (QuotaService → Redis)
                                         │
                                   generateTransactionId (SecureRandom, 16 bytes, base64url)
                                         │
                                   buildAuthorizationRequest (OpenID4VP JAR — TODO Phase 2)
                                         │
                                   persistSession (verification_sessions + RLS)
                                         │
                              ◄── TransactionResponse (by_value | by_reference)
                                   + Transaction-Id header
```

### 3.2 Wallet Presentation (OpenID4VP direct_post)

```
Wallet ──POST /wallet/response──► (OpenID4VP endpoint — Phase 2)
                                        │
                                  validateNonce (one-time use, from verification_sessions)
                                        │
                                  dispatchVpToken (VpTokenDispatcher)
                                        │
                              ┌─────────┴──────────┐
                              ▼                    ▼
                       SdJwtVpHandler         MdocVpHandler
                       (if token~)            (if CBOR prefix)
                              │                    │
                       1. algo check          1. CBOR decode
                       2. signature           2. COSE_Sign1 verify
                       3. expiry              3. ValidityInfo
                       4. issuer trust        4. issuer trust (X5C)
                       5. disclosures         5. namespace items
                              └─────────┬──────────┘
                                        ▼
                                  VerificationResult (immutable record)
                                  — never stores raw vp_token —
                                        │
                                  persistResult (verification_results + RLS)
                                        │
                                  triggerWebhook (async, HMAC-signed)
```

### 3.3 Poll Wallet Response

```
Client ──GET /ui/presentations/{id}──► PresentationController
                                              │
                                        validateApiKey
                                              │
                                        lookupResult (verification_results WHERE tenant_id = ?)
                                              │
                                   ┌──────────┴──────────┐
                                   ▼                     ▼
                            VpTokenWalletResponse   ErrorWalletResponse
                            (disclosed claims)      (error + description)
```

---

## 4. Credential Verification Engine

### 4.1 Format Detection

`VpTokenDispatcher.detectFormat(rawVpToken)`:

| Signal | Format |
|--------|--------|
| Contains `~` | `SD_JWT_VC` |
| Starts with `o2` or `pA` (base64url of CBOR `0xa2`/`0xd2`) | `MDOC_ISO_18013_5` |
| Default | `SD_JWT_VC` |

### 4.2 SD-JWT VC Pipeline (SdJwtVpHandler)

```
Token: <Issuer-JWT>~<Disclosure-1>~<Disclosure-N>~[KB-JWT]

1. Split on ~ → parts[0] = issuer JWT, parts[1..N-1] = disclosures
2. Parse issuer JWT with Nimbus JOSE+JWT SignedJWT.parse()
3. Check alg header: must be ES256 or ES384. Reject alg:none, RS256, HS256.
4. ECDSAVerifier.verify(issuerPublicKey) → SIGNATURE_INVALID on failure
5. claims.getExpirationTime() < Instant.now() → CREDENTIAL_EXPIRED
6. trustedIssuers.isTrusted(claims.getIssuer()) → ISSUER_NOT_TRUSTED
7. Decode each disclosure: base64url([salt, claim_name, claim_value])
8. Return VerificationResult.success(sessionId, tenantId, DisclosedClaims)
```

### 4.3 mDoc Pipeline (MdocVpHandler)

```
Token: base64url(CBOR DeviceResponse)

1. Base64url decode → byte[]
2. CBORObject.DecodeFromBytes(bytes)
3. Extract docType, issuerSigned, issuerAuth (COSE_Sign1)
4. [Phase 2] Verify COSE_Sign1 signature against issuer X5C chain
5. Extract nameSpaces[docType] → elementIdentifier:elementValue pairs
6. Return VerificationResult.success(sessionId, tenantId, DisclosedClaims)
```

### 4.4 TrustedIssuerRegistry

`CaffeineTrustedIssuerRegistry`:
- Caffeine cache: 1000 entries max, 72h TTL
- On cache miss: fetch issuer metadata from Trusted List endpoint
- On fetch failure: serve stale cache + emit `eudi.trust.stale_cache` metric + alert

---

## 5. Multi-Tenancy

### 5.1 API Key Authentication

```
X-API-Key: sk_live_xxxxxxxxxxxxx
                │
         SHA-256 hex
                │
         SELECT tenant_id FROM api_keys
         WHERE key_hash = ?
         AND revoked_at IS NULL
                │
         SET LOCAL app.current_tenant_id = '{uuid}'
                │
         TenantContext(tenantId, slug, plan, monthlyQuota)
```

Keys stored as SHA-256 hex. Plaintext never persisted. First 8 chars stored as `key_prefix` for dashboard display.

### 5.2 Row Level Security

```sql
-- verification_sessions
CREATE POLICY tenant_isolation_sessions ON verification_sessions
    USING (tenant_id = current_setting('app.current_tenant_id')::UUID);

-- verification_results
CREATE POLICY tenant_isolation_results ON verification_results
    USING (tenant_id = current_setting('app.current_tenant_id')::UUID);
```

PgBouncer runs in transaction mode. `SET LOCAL app.current_tenant_id` is scoped to the transaction — automatically reset on commit/rollback.

---

## 6. Quota Enforcement

```
Redis key: quota:{tenant_id}:{YYYY}:{MM}

checkAndIncrement(tenantId):
  1. GET quota:{tenantId}:{year}:{month}         → current count
  2. if count >= limit: throw QuotaExceededException
  3. INCR quota:{tenantId}:{year}:{month}         → new count (atomic)
  4. if newCount >= limit * 0.8: log warn + metric

Sync job (every 5 min):
  UPSERT quota_counters SET count = <redis value>, last_synced = now()
  WHERE tenant_id = ? AND year_month = ?
```

---

## 7. Webhook Delivery

```
After successful verification:
  WebhookDeliveryService.deliver(url, payload, secret, tenantId) [async]

Retry schedule:
  attempt 1 → immediate
  attempt 2 → 30 seconds
  attempt 3 → 5 minutes
  attempt 4 → 30 minutes
  attempt 5 → 2 hours → PERMANENTLY FAILED

Signature:
  X-EUDI-Signature: t={timestamp},v1={hmac}
  hmac = HMAC-SHA256(secret, timestamp + "." + body)
  Replay window: reject if |now - t| > 300 seconds

SSRF protection (WebhookUrlValidator):
  Validate at registration AND at every delivery attempt.
  Blocks: RFC1918, loopback (127.x), link-local (169.254.x), non-HTTPS.
```

---

## 8. Database Schema (Summary)

| Table | Purpose | RLS |
|-------|---------|-----|
| `tenants` | Tenant registry, plan, quota | No |
| `api_keys` | SHA-256 hashed keys, prefix | No |
| `verification_sessions` | OpenID4VP lifecycle (pending→completed) | Yes |
| `verification_results` | Disclosed claims only (no raw VP) | Yes |
| `audit_log` | Append-only, HMAC-SHA256 tamper detection | No (append only) |
| `webhook_deliveries` | Retry tracking, idempotency | No |
| `quota_counters` | Postgres mirror of Redis quota state | No |

Managed by Flyway migrations V001–V008. No schema changes outside migrations.

---

## 9. Security Constraints

| Control | Implementation |
|---------|----------------|
| JWS allowlist | `Set.of(ES256, ES384)` — checked in `SdJwtVpHandler` before signature verification |
| SSRF blocklist | `WebhookUrlValidator` — regex patterns + InetAddress resolution, fail-closed |
| Audit immutability | `eudi_app` DB role: INSERT+SELECT only on `audit_log` |
| Data minimization | `disclosed_claims JSONB` stores `{credential_type, issuer, claims{}}` — never raw VP |
| Timing attack prevention | `ApiKeyResolver.sha256Hex()` — `MessageDigest` constant-time implementation |
| Webhook integrity | HMAC-SHA256 signature, 300s replay window |

---

## 10. Observability

Actuator endpoints: `/actuator/health`, `/actuator/metrics`, `/actuator/prometheus`

Key metrics:
- `verifier.transactions.initiated{tenant}` — counter
- `eudi.quota.exceeded{tenant}` — counter
- `eudi.quota.warning{tenant}` — counter
- `eudi.webhooks.delivered{tenant}` — counter
- `eudi.webhooks.failed{tenant}` — counter
- `eudi.webhooks.permanent_failure{tenant}` — counter
- `eudi.trust.stale_cache` — counter (Phase 2: alerting)

---

## 11. Development Profiles

| Profile | Use | Disables |
|---------|-----|---------|
| (default) | Full stack | Nothing |
| `swagger` | API docs without infra | DataSource, JPA, Flyway, Redis, Bucket4j |
| `dev` | Docker Compose local | Nothing — uses local Postgres/Redis |

---

## 12. Phase 2 Architecture Additions

- OpenID4VP wallet-facing endpoints (`/wallet/request.jwt/{id}`, `/wallet/response`)
- JAR signing with EC private key (JWK keystore)
- Real `ApiKeyResolver` DB lookup (replace stub)
- Real `PresentationService` session persistence (replace in-memory stubs)
- K8s: HPA, PgBouncer sidecar, EKS eu-west-3
- Prometheus Alertmanager rules + Grafana dashboard
- Dashboard React SPA (5 screens)
