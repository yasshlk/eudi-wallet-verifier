# EUDI Wallet Verifier

## The Problem

eIDAS 2.0 mandates that every EU citizen gets a Digital Identity Wallet by 2026. Banks, insurers, and regulated entities must **verify** credentials presented by these wallets — but the EU Commission only publishes a reference specification, not a turnkey verifier.

Building a compliant verifier from scratch means implementing:
- OpenID4VP presentation protocol with multiple response modes
- Two incompatible credential formats (SD-JWT VC + ISO 18013-5 mDoc)
- DCQL (Digital Credentials Query Language) evaluation
- Trusted issuer chain validation across 27 member states
- Tenant isolation, audit logging, and RGPD data minimization

This project solves that. One API call, any EU wallet, any credential format.

---

## How It Works

```
┌──────────────┐     POST /ui/presentations      ┌───────────────────┐
│              │ ──────────────────────────────►   │                   │
│  Your App    │     ◄── transaction_id + QR/URI  │  EUDI Verifier    │
│  (Relying    │                                  │  Endpoint         │
│   Party)     │     GET  /{transactionId}        │                   │
│              │ ──────────────────────────────►   │  ┌─────────────┐ │
│              │     ◄── disclosed_claims / error  │  │verifier-core│ │
└──────────────┘                                  │  │ SD-JWT + mDoc│ │
                                                  │  └─────────────┘ │
┌──────────────┐     OpenID4VP direct_post        │                   │
│  EU Wallet   │ ──────────────────────────────►  │  PostgreSQL 16    │
│  (Holder)    │     ◄── redirect                 │  Redis 7          │
└──────────────┘                                  └───────────────────┘
```

**Flow:**
1. Your app calls `POST /ui/presentations` with a DCQL query describing which credentials you need
2. Verifier returns a `transaction_id` + either an inline authorization request (`by_value`) or a `request_uri` (`by_reference`)
3. You show the QR code / deep link to the user's wallet
4. The wallet posts the VP token directly to the verifier (`direct_post` / `direct_post.jwt`)
5. Your app polls `GET /{transactionId}` to retrieve the verified disclosed claims

Raw VP tokens are **never persisted** (RGPD Art. 25). Only the disclosed claim values are stored.

---

## Tech Stack

| Component | Version | Role |
|-----------|---------|------|
| Java | 21 LTS | Sealed interfaces, records, pattern matching |
| Spring Boot | 3.4.1 | REST API, security, actuator |
| PostgreSQL | 16 | Sessions, results, audit log (RLS) |
| Redis | 7 | Quota counters (INCR), rate limit state |
| Nimbus JOSE+JWT | 9.40 | SD-JWT VC parsing, JWS verification |
| CBOR (upokecenter) | 4.5.6 | mDoc / ISO 18013-5 decoding |
| Bucket4j | 0.12.10 | Per-tenant rate limiting |
| Flyway | (Boot managed) | Schema migrations V001-V008 |
| JaCoCo | 0.8.12 | 80% coverage gate |

---

## Project Structure

```
eudi-wallet/
├── pom.xml                          Parent BOM (Spring Boot 3.4.1, Java 21)
│
├── verifier-core/                   Pure Java library — zero Spring dependency
│   ├── protocol/
│   │   ├── VpTokenHandler<T>        Generic dispatch interface per credential format
│   │   ├── VpTokenDispatcher        Format detection (~→SD-JWT, 0xa2→mDoc) + routing
│   │   └── TrustedIssuerRegistry    Interface for issuer trust lookup
│   ├── credential/
│   │   ├── SdJwtVpHandler           SD-JWT: parse → algo check → sig → expiry → trust → disclosures
│   │   └── MdocVpHandler            mDoc: CBOR decode → MSO → validity → trust → device auth
│   ├── model/
│   │   ├── VerificationRequest      Immutable request: nonce + tenantId
│   │   └── VerificationResult       Immutable result: verified + disclosedClaims (never raw VP)
│   └── cache/
│       └── CaffeineTrustedIssuerRegistry
│
├── api-gateway/                     Spring Boot REST API
│   ├── controller/
│   │   ├── PresentationController   /ui/presentations (v1 + v2), wallet response, events
│   │   └── UtilityController        /utilities/validations/*, /utilities/process/*
│   ├── model/                       20 DTOs + 8 enums (matches EU Commission OpenAPI spec)
│   ├── service/
│   │   ├── PresentationService      Transaction lifecycle, tenant auth, quota
│   │   ├── UtilityService           Standalone validation/processing (no auth)
│   │   └── QuotaService             Redis INCR monthly counters per tenant
│   ├── security/
│   │   ├── ApiKeyResolver           SHA-256 hash lookup, constant-time compare
│   │   └── TenantContext            Record: tenantId, slug, plan, monthlyQuota
│   ├── webhook/
│   │   ├── WebhookDeliveryService   5-retry exponential backoff, HMAC-SHA256 signing
│   │   └── WebhookUrlValidator      SSRF blocklist (RFC1918, loopback, link-local, metadata)
│   └── resources/
│       ├── application.yml
│       ├── application-swagger.yml  Boots without DB/Redis for API doc browsing
│       └── db/migration/            V001-V008 Flyway migrations
│
├── dashboard/                       React SPA (Phase 2)
│
└── infra/
    ├── docker/
    │   ├── docker-compose.yml       Postgres 16 + Redis 7 + API Gateway
    │   └── Dockerfile               Multi-stage build, ZGC, non-root user
    └── supervisor-v1.sh             Phase gate enforcer (6 checks)
```

---

## API Reference

Implements the [EU Commission Verifier Endpoint](https://github.com/eu-digital-identity-wallet) OpenAPI specification.

### Verifier API — `/ui/presentations`

All endpoints require `X-API-Key` header.

#### `POST /ui/presentations` — Initialize Transaction (v1)

Creates an OpenID4VP authorization request. Returns `by_value` (inline JWT) or `by_reference` (request_uri).

**Request:**
```json
{
  "dcql_query": {
    "credentials": [
      {
        "id": "pid",
        "format": "vc+sd-jwt",
        "claims": [
          { "path": ["given_name"] },
          { "path": ["family_name"] },
          { "path": ["birth_date"] }
        ]
      }
    ]
  },
  "nonce": "a1b2c3d4-unique-nonce",
  "jar_mode": "by_reference",
  "response_mode": "direct_post",
  "request_uri_method": "get",
  "profile": "openid4vp"
}
```

Required: `dcql_query`, `nonce`. Everything else optional.

**Response (by_reference):**
```json
{
  "transaction_id": "xK9mQ2...",
  "client_id": "verifier-endpoint",
  "request_uri": "/wallet/request.jwt/xK9mQ2...",
  "request_uri_method": "get"
}
```

Response header: `Transaction-Id: xK9mQ2...`

#### `POST /ui/presentations/v2` — Initialize Transaction (v2)

Same as v1 but adds `authorization_request_uri` for same-device wallet invocation.

Additional response header: `Authorization-Request-Uri: openid4vp://...`

#### `GET /ui/presentations/{transactionId}` — Get Wallet Response

Returns one of:

**Success** — wallet presented valid credentials:
```json
{
  "vp_token": { ... }
}
```

**Error** — wallet returned an error:
```json
{
  "error": "access_denied",
  "error_description": "User declined presentation"
}
```

Query param: `response_code` (optional, for same-device flow).

#### `GET /ui/presentations/{transactionId}/events` — Transaction Events

```json
{
  "transaction_id": "xK9mQ2...",
  "last_updated": "2026-04-05T14:30:00Z",
  "events": [
    { "type": "transaction_initialized", "timestamp": "...", "actor": "Verifier" },
    { "type": "wallet_response_received", "timestamp": "...", "actor": "Wallet" }
  ]
}
```

### Utility API — `/utilities`

No authentication required.

| Method | Path | Input | Output |
|--------|------|-------|--------|
| `POST` | `/utilities/validations/msoMdoc/deviceResponse` | `device_response` (form) + optional `issuer_chain` | `MsoMdocDocument[]` or validation failure |
| `POST` | `/utilities/validations/sdJwtVc` | `sd_jwt_vc` + `nonce` (form) + optional `issuer_chain` | Disclosed claims map or `SdJwtVcValidationError[]` |
| `POST` | `/utilities/process/sdJwtVc` | `sd_jwt_vc` (form) | Disclosed claims map (no validation, disclosures only) |
| `GET` | `/utilities/attestationClassifications` | — | Configured attestation classifications |

### Swagger UI

Browse the full API without running any infrastructure:

```bash
mvn spring-boot:run -pl api-gateway -Dspring-boot.run.profiles=swagger
# http://localhost:8080/swagger-ui.html
```

The `swagger` profile disables DataSource, Hibernate, Flyway, Redis, and Bucket4j. Boots in ~1.3s.

---

## Database Schema

8 Flyway migrations. Row-Level Security on session and result tables.

### ERD

```
tenants
├── id              UUID PK
├── slug            VARCHAR(63) UNIQUE
├── name            VARCHAR(255)
├── plan            VARCHAR(32)        -- starter | growth | scale | enterprise
├── monthly_quota   INTEGER            -- max verifications/month
├── created_at      TIMESTAMPTZ
└── suspended_at    TIMESTAMPTZ

api_keys
├── id              UUID PK
├── tenant_id       UUID FK → tenants
├── key_hash        CHAR(64)           -- SHA-256 hex, never plaintext
├── key_prefix      VARCHAR(8)         -- first 8 chars for dashboard display
├── label           VARCHAR(128)
├── created_at      TIMESTAMPTZ
└── revoked_at      TIMESTAMPTZ

verification_sessions                   [RLS ENABLED]
├── id                      UUID PK
├── tenant_id               UUID FK → tenants
├── nonce                   CHAR(43) UNIQUE  -- base64url(32 bytes), one-time use
├── state                   VARCHAR(32)      -- pending | completed | expired | cancelled
├── presentation_definition JSONB
├── expires_at              TIMESTAMPTZ      -- now() + 5 minutes
├── created_at              TIMESTAMPTZ
└── completed_at            TIMESTAMPTZ

verification_results                    [RLS ENABLED]
├── id               UUID PK
├── session_id       UUID FK → verification_sessions
├── tenant_id        UUID FK → tenants
├── verified         BOOLEAN
├── failure_reason   VARCHAR(64)        -- CREDENTIAL_EXPIRED | ISSUER_NOT_TRUSTED | ...
├── disclosed_claims JSONB              -- {credential_type, issuer, claims{}} — never raw VP
├── issuer_did       TEXT
├── credential_type  VARCHAR(128)
└── created_at       TIMESTAMPTZ

audit_log                               [APPEND-ONLY — no UPDATE/DELETE]
├── id              BIGSERIAL PK
├── tenant_id       UUID FK → tenants
├── session_id      UUID FK → verification_sessions
├── event_type      VARCHAR(64)
├── actor           VARCHAR(128)
├── ip_address      INET
├── payload_hash    CHAR(64)            -- SHA-256 of event payload
├── hmac_sig        CHAR(64)            -- HMAC-SHA256(row_data, audit_key) — tamper detection
└── created_at      TIMESTAMPTZ

webhook_deliveries
├── id              UUID PK
├── tenant_id       UUID FK → tenants
├── session_id      UUID FK → verification_sessions
├── endpoint_url    TEXT
├── payload_hash    CHAR(64)            -- SHA-256 for idempotency
├── attempt_number  SMALLINT
├── http_status     SMALLINT
├── delivered_at    TIMESTAMPTZ
├── next_retry_at   TIMESTAMPTZ
└── created_at      TIMESTAMPTZ

quota_counters                          [Postgres mirror of Redis state]
├── tenant_id       UUID FK → tenants   ── PK
├── year_month      CHAR(7)             ── PK    -- 'YYYY-MM'
├── count           BIGINT
└── last_synced     TIMESTAMPTZ
```

### Tenant Isolation

- **RLS policies** on `verification_sessions` and `verification_results`:
  ```sql
  CREATE POLICY tenant_isolation_sessions ON verification_sessions
      USING (tenant_id = current_setting('app.current_tenant_id')::UUID);
  ```
- Tenant binding per request: `SET LOCAL app.current_tenant_id = '{uuid}'` via PgBouncer transaction mode
- `audit_log`: app user has `INSERT + SELECT` only — no `UPDATE`, no `DELETE`

### Migrations

| Migration | Creates |
|-----------|---------|
| V001 | `tenants` — tenant registry with plan + quota |
| V002 | `api_keys` — SHA-256 hashed keys, prefix for display |
| V003 | `verification_sessions` — OpenID4VP lifecycle + RLS |
| V004 | `verification_results` — disclosed claims only (RGPD) + RLS |
| V005 | `audit_log` — append-only, HMAC tamper detection |
| V006 | `webhook_deliveries` — retry tracking + idempotency |
| V007 | `quota_counters` — Postgres mirror of Redis counters |
| V008 | `eudi_app` role grants — audit_log restricted to INSERT+SELECT |

---

## Verification Engine

### Format Detection

`VpTokenDispatcher` routes tokens by inspecting the raw string:

| Signal | Detected Format |
|--------|----------------|
| Contains `~` (tilde) | SD-JWT VC |
| Starts with `o2` or `pA` (base64url of CBOR tags `0xa2`/`0xd2`) | mDoc ISO 18013-5 |
| Default (contains dots) | SD-JWT VC |

### SD-JWT VC Pipeline — `SdJwtVpHandler`

Token format: `<Issuer-signed JWT>~<Disclosure 1>~<Disclosure 2>~[KB-JWT]`

```
1. Algorithm check     ES256 / ES384 only. Rejects alg:none, RS256, HS256.
         │
2. Signature verify    ECDSAVerifier with issuer's EC public key
         │
3. Expiry check        exp claim vs Instant.now()
         │
4. Issuer trust        Lookup in TrustedIssuerRegistry (Caffeine: 1000 entries, 72h TTL)
         │
5. Disclosure extract  base64url decode each tilde-delimited disclosure → [salt, name, value]
         │
   ✓ VerificationResult.success(sessionId, tenantId, DisclosedClaims)
```

### mDoc Pipeline — `MdocVpHandler`

```
1. CBOR decode         Base64url → CBORObject.DecodeFromBytes
         │
2. MSO verify          COSE_Sign1 signature on Mobile Security Object
         │
3. ValidityInfo        Check signed/validFrom/validUntil
         │
4. Issuer trust        X5C chain validation against Trusted List
         │
5. DocType match       Verify docType matches requested document type
         │
6. Device auth         MAC or ECDSA proving device possession
         │
7. Namespace extract   issuerSigned.nameSpaces[docType] → elementIdentifier:elementValue
         │
   ✓ VerificationResult.success(sessionId, tenantId, DisclosedClaims)
```

---

## Security

| Constraint | Implementation |
|------------|----------------|
| **JWS allowlist** | `Set.of(ES256, ES384)` — `alg:none` rejected at parse, RS256 at algo check |
| **API key hashing** | SHA-256 hex stored in DB. Plaintext never persisted. Constant-time lookup. |
| **Tenant isolation** | PostgreSQL RLS policies + `SET LOCAL app.current_tenant_id` per request |
| **SSRF blocklist** | RFC1918 (10.x, 172.16-31.x, 192.168.x), loopback (127.x), link-local (169.254.x), non-HTTPS |
| **Webhook integrity** | `X-EUDI-Signature: t={ts},v1={hmac}` — HMAC-SHA256, 300s replay window |
| **Data minimization** | Raw VP tokens never persisted. Only `{credential_type, issuer, claims{}}` stored. (RGPD Art. 25) |
| **Audit immutability** | `eudi_app` role: INSERT+SELECT only on `audit_log`. HMAC-SHA256 per row for tamper detection. |
| **Quota enforcement** | Redis INCR atomic counter. 80% warning threshold. Synced to Postgres every 5 min. |

### Webhook Retry Schedule

| Attempt | Delay |
|---------|-------|
| 1 | Immediate |
| 2 | 30 seconds |
| 3 | 5 minutes |
| 4 | 30 minutes |
| 5 | 2 hours → PERMANENTLY FAILED |

Signature: `HMAC-SHA256(secret, timestamp + "." + body)` — reject if `|now - t| > 300s`.

---

## Setup

### Prerequisites

- Java 21+
- Maven 3.9+
- Docker

### Start Infrastructure

```bash
docker compose -f infra/docker/docker-compose.yml up postgres redis -d
```

| Service | Port | Credentials |
|---------|------|-------------|
| PostgreSQL | 5432 | `eudi` / `eudi` / `eudi_verifier` |
| Redis | 6379 | No auth, 256MB allkeys-lru |

### Build & Run

```bash
mvn install -N -q                                    # install parent pom
mvn install -pl verifier-core -q                     # install core to local .m2
mvn spring-boot:run -pl api-gateway                  # start on :8080
```

Flyway runs V001-V008 automatically on startup.

### Docker (full stack)

```bash
docker compose -f infra/docker/docker-compose.yml up
```

Multi-stage image: `maven:3.9.6-eclipse-temurin-21-alpine` → `eclipse-temurin:21-jre-alpine`. Non-root user. ZGC. 75% RAM.

### Environment Variables

| Variable | Default | Required |
|----------|---------|----------|
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/eudi_verifier` | Full mode |
| `DATABASE_USER` | `eudi` | Full mode |
| `DATABASE_PASSWORD` | `eudi` | Full mode |
| `REDIS_HOST` | `localhost` | Full mode |
| `REDIS_PORT` | `6379` | Full mode |
| `SPRING_PROFILES_ACTIVE` | — | Set `swagger` for docs-only mode |

---

## Testing

### Run All Tests

```bash
mvn verify -pl verifier-core,api-gateway -am
```

### Phase Gate — 6 Checks

```bash
bash infra/supervisor-v1.sh
```

```
╔══════════════════════════════════════════════════════════╗
║  EUDI Verifier — Phase Gate Supervisor v1                ║
╚══════════════════════════════════════════════════════════╝

Gate 0 — Maven build (compile + test)
Gate 1 — JaCoCo coverage >= 80% (verifier-core)
Gate 2 — TenantIsolationTest (multi-tenant data isolation)
Gate 3 — WebhookSsrfBlocklistTest (SSRF prevention)
Gate 4 — JwsAlgorithmAllowlistTest (ES256/ES384 only)
Gate 5 — ArfConformanceSmokeTest (SD-JWT + mDoc flows)
```

### Key Test Classes

| Test | Module | Verifies |
|------|--------|----------|
| `ArfConformanceSmokeTest` | verifier-core | SD-JWT happy path, expired, untrusted issuer, wrong key, unsupported format, disclosed claims shape |
| `JwsAlgorithmAllowlistTest` | verifier-core | ES256 accepted, ES384 accepted, RS256 rejected, alg:none rejected |
| `TenantIsolationTest` | api-gateway | Unknown key rejected, cross-tenant access blocked, null/revoked key rejected, quota enforced |
| `WebhookSsrfBlocklistTest` | api-gateway | 13 blocked URL patterns, parameterized test across all RFC1918 ranges |

---

## CI/CD

GitHub Actions (`.github/workflows/ci.yml`):

```yaml
trigger: push to main, pull requests
services: postgres:16 + redis:7
steps:
  1. mvn verify -pl verifier-core,api-gateway -am
  2. bash infra/supervisor-v1.sh
```

---

## Roadmap

| Version | Status | Scope |
|---------|--------|-------|
| `v0.1.0-mvp` | **Current** | Commission-compliant API, SD-JWT + mDoc, multi-tenant RLS, webhooks, phase gate |
| `v0.2.0-saas-core` | Next | Dashboard (5 screens), Prometheus/Grafana, K8s EKS, DORA evidence pack |
| `v1.0.0` | Planned | Production GA, full ARF conformance suite, sovereign hosting option |
