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
| Redis | 7 | Quota counters (INCR), rate limit state, dedup keys |
| Nimbus JOSE+JWT | 9.40 | SD-JWT VC parsing, JWS verification |
| CBOR (upokecenter) | 4.5.6 | mDoc / ISO 18013-5 decoding |
| Bucket4j | 0.12.10 | Per-tenant + per-IP rate limiting |
| Flyway | (Boot managed) | Schema migrations V001-V008 |
| JaCoCo | 0.8.12 | 80% coverage gate |
| Sentry | 7.18 | Exception monitoring (RGPD-safe, no PII) |
| Stripe | (Java SDK) | Subscription billing, metered usage, webhooks |
| Brevo | (REST v3) | Transactional email (quota alerts, welcome, trust alerts) |
| React + Vite | 5 / 5 | Dashboard SPA — TypeScript, violet design system |
| Prometheus + Grafana | latest | Metrics, alerting, dashboards |
| Alertmanager | latest | Alert routing → Brevo SMTP |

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
│   │   ├── VerificationController   /v1/verifications — SaaS API (X-API-Key auth)
│   │   ├── conformance/
│   │   │   └── ConformanceController POST /public/conformance/check — ARF 1.4 checks, no auth
│   │   └── UtilityController        /utilities/validations/*, /utilities/process/*
│   ├── model/                       20 DTOs + 8 enums (matches EU Commission OpenAPI spec)
│   ├── service/
│   │   ├── PresentationService      Transaction lifecycle, tenant auth, quota
│   │   ├── QuotaService             Redis INCR counters, 80%/100% threshold alerts
│   │   ├── TrustListService         EU LOTL polling, snapshot diff, revocation events
│   │   ├── TrustAlertNotificationService  @EventListener — fan-out revocation emails (Growth+)
│   │   ├── BrevoEmailService        Welcome, quota warn (80%/100%), trust revoked, payment failed
│   │   └── StripeService            Subscription create/cancel, usage records, webhook handling
│   ├── config/
│   │   ├── RequiredEnvValidator     EnvironmentPostProcessor — fails fast on missing prod vars
│   │   ├── SentryConfig             RGPD-safe BeforeSendCallback — scrubs auth headers + PII
│   │   └── PublicEndpointSecurityConfig  Spring Security @Order(1) — /public/** no auth
│   ├── security/
│   │   ├── ApiKeyResolver           SHA-256 hash lookup, constant-time compare
│   │   └── TenantContext            Record: tenantId, slug, plan, monthlyQuota
│   ├── webhook/
│   │   ├── WebhookDeliveryService   5-retry exponential backoff, HMAC-SHA256 signing
│   │   └── WebhookUrlValidator      SSRF blocklist (RFC1918, loopback, link-local, metadata)
│   └── resources/
│       ├── application.yml          Sentry, rate limits, trust list refresh interval
│       ├── application-swagger.yml  Boots without DB/Redis for API doc browsing
│       └── db/migration/            V001-V008 Flyway migrations
│
├── dashboard/                       React + Vite SPA — violet design system (#9333ea)
│   ├── Dockerfile                   Multi-stage Node 20 build → nginx:alpine
│   ├── nginx-spa.conf               SPA fallback, /assets/ immutable cache, security headers
│   └── src/main/frontend/
│       └── src/screens/
│           ├── LandingScreen        Public landing page with pricing + ARF Checker nav link
│           ├── OverviewScreen       Dashboard home — FirstVerificationCard when quota=0
│           └── ConformanceCheckerScreen  /tools/conformance — public, no auth
│
├── docs/
│   ├── runbook.md                   Service map, triage commands, rollback, SLO table
│   ├── runbook-incidents.md         7 incident playbooks (API down, billing dispute, LOTL stale…)
│   ├── runbook-rotation.md          9 secret rotation procedures
│   ├── runbook-backups.md           RPO/RTO, backup/restore commands, lifecycle policy
│   └── plans/                       Agent automation plans, supervisor logs
│
└── infra/
    ├── docker/
    │   ├── docker-compose.dev.yml   Dev stack: Postgres 16 + Redis 7 + API Gateway
    │   ├── docker-compose.prod.yml  Full prod stack (8 services, log rotation, healthchecks)
    │   ├── Dockerfile               Multi-stage JVM build, ZGC, non-root user
    │   └── deploy.sh                9-step VPS bootstrap (apt → clone → env → TLS → compose)
    ├── monitoring/
    │   ├── prometheus.yml           Scrape config for api-gateway + self
    │   ├── prometheus-rules.yaml    9 alert rules (ApiGatewayDown, HighErrorRate, P95Latency…)
    │   └── alertmanager.yml         Brevo SMTP routing — critical 1h / default 4h repeat
    ├── nginx/
    │   └── nginx.conf               TLS termination, reverse proxy for API + dashboard
    └── scripts/
        ├── backup-pg.sh             Nightly pg_dump → S3-compatible, exit 1 on failure
        └── restore-pg.sh            Restore with explicit DB name confirmation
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

### SaaS Verification API — `/v1/verifications`

Requires `X-API-Key` header (tenant API key).

#### `POST /v1/verifications` — Create Verification Session

```bash
curl -X POST https://api.example.com/v1/verifications \
  -H "X-API-Key: sk_live_your_key" \
  -H "Content-Type: application/json" \
  -d '{
    "dcql_query": {
      "credentials": [{ "id": "pid", "format": "vc+sd-jwt",
        "claims": [{"path":["given_name"]},{"path":["family_name"]}] }]
    },
    "nonce": "a1b2c3d4-unique-nonce"
  }'
```

**Response:**
```json
{
  "session_id": "xK9mQ2...",
  "qr_url": "https://api.example.com/openid4vp/xK9mQ2.../request",
  "deeplink": "openid4vp://..."
}
```

Returns `402 TENANT_QUOTA_EXCEEDED` when monthly quota is exhausted.

### Public Tools — `/public`

No authentication required.

#### `POST /public/conformance/check` — ARF 1.4 Conformance Check

Rate-limited: 10 requests/minute per IP.

```bash
curl -X POST https://api.example.com/public/conformance/check \
  -H "Content-Type: application/json" \
  -d '{"token": "<sd-jwt-vc-or-vp-token>", "format": "sd_jwt_vc"}'
```

**Response:**
```json
{
  "passed": true,
  "checks": [
    {"id": "VC-01", "name": "Algorithm allowlist", "passed": true},
    {"id": "VC-02", "name": "Nonce present",       "passed": true},
    {"id": "VC-03", "name": "Issuer present",       "passed": true},
    {"id": "VC-04", "name": "Not expired",          "passed": true},
    {"id": "VC-05", "name": "_sd_alg = sha-256",    "passed": true}
  ],
  "duration_ms": 3
}
```

Also available as a browser tool at `https://your-domain/tools/conformance`.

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

- Java 21+, Maven 3.9+, Docker
- (Production) VPS with Ubuntu 22.04+, domain with DNS A record, Stripe + Brevo accounts

### Local Development

```bash
# 1. Start infrastructure
docker compose -f infra/docker/docker-compose.dev.yml up postgres redis -d

# 2. Build
mvn install -N -q
mvn install -pl verifier-core -q
mvn spring-boot:run -pl api-gateway          # API on :8080

# 3. Frontend
cd dashboard/src/main/frontend
npm install && npm run dev                   # Dashboard on :5173
```

Or with Make:

```bash
make dev          # Docker full stack (postgres + redis + api-gateway)
make test         # Full test suite
make frontend-dev # Vite dev server
```

### Environment Variables

Copy `.env.example` → `.env` and fill in values. The app validates all required vars at startup in `prod` profile and aborts with a clear error list if any are missing or malformed.

**Required in `prod` profile:**

| Variable | Format | Purpose |
|----------|--------|---------|
| `JWT_SIGNING_KEY` | ≥32 chars | Dashboard session signing |
| `STRIPE_SECRET_KEY` | `sk_live_…` / `sk_test_…` | Billing |
| `STRIPE_WEBHOOK_SECRET` | `whsec_…` | Stripe webhook verification |
| `BREVO_API_KEY` | `xkeysib-…` | Transactional email |
| `ADMIN_KEY_HASH` | 64 hex chars (SHA-256) | Admin API authentication |
| `SPRING_DATASOURCE_PASSWORD` | non-empty | PostgreSQL auth |
| `SPRING_DATA_REDIS_PASSWORD` | non-empty | Redis auth |

**Optional (sensible defaults):**

| Variable | Default | Purpose |
|----------|---------|---------|
| `TRUST_LIST_REFRESH_INTERVAL_MS` | `3600000` | EU LOTL poll interval (1h) |
| `SANDBOX_ENABLED` | `false` | Enable `sk_test_` key environment |
| `SENTRY_DSN` | _(empty = off)_ | Exception monitoring |
| `BACKUP_S3_BUCKET` | — | Nightly backup target |
| `ALERT_EMAIL_TO` | — | Ops alert destination |

### Production Deploy

Requires: VPS SSH access, domain pointing at VPS, Stripe + Brevo accounts, container registry with pushed images.

```bash
# 1. Tag a release — triggers CI to build + push images
git tag v0.2.0 && git push origin v0.2.0

# 2. On the VPS (or via @vps-deploy agent)
export DOMAIN=verify.example.com
export EMAIL=ops@example.com
export REGISTRY=ghcr.io/your-org
export VERSION=v0.2.0
curl -fsSL https://raw.githubusercontent.com/your-org/eudi-wallet/main/infra/docker/deploy.sh | bash
```

The 9-step script handles: apt packages → repo clone → `.env` generation → Let's Encrypt TLS → nginx → Docker Compose up → health poll → demo tenant seed → cron (certbot renew + nightly backup).

See `.claude/agents/vps-deploy.md` for the full agent-assisted deploy procedure including rollback.

---

## Testing

### Run All Tests

```bash
mvn verify -pl verifier-core,api-gateway -am
# 161 tests, 0 failures
```

Or with Make:

```bash
make test        # full suite including Testcontainers integration tests
make test-unit   # unit tests only (no Docker required)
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
| `WebhookDnsRebindingTest` | api-gateway | DNS rebinding at delivery time blocked (registration-only validation is insufficient) |
| `TrustAnchorRevocationAlertTest` | api-gateway | LOTL diff detection, email fan-out to Growth+ tenants, Redis dedup |
| `QuotaWarningEmailTest` | api-gateway | 80%/100% threshold emails, dedup via Redis, Starter-only gate |
| `RequiredEnvValidatorTest` | api-gateway | All 7 required vars validated, prod-only, collects all errors |

---

## CI/CD

Two GitHub Actions workflows:

**`.github/workflows/ci.yml`** — runs on every push and PR:
```
trigger: push to main, pull_request
services: postgres:16 + redis:7
steps:
  1. mvn verify -pl verifier-core,api-gateway -am
  2. bash infra/supervisor-v1.sh  (phase gate — 6 checks)
```

**`.github/workflows/release.yml`** — runs on version tag push:
```
trigger: push tag v*
steps:
  1. mvn package -pl verifier-core,api-gateway -DskipTests
  2. docker build → ghcr.io/<org>/eudi-api-gateway:<tag> + :latest
  3. docker build dashboard/ → ghcr.io/<org>/eudi-dashboard:<tag> + :latest
  4. docker push (both images, both tags)
```

Deploy after a release tag:
```bash
git tag v0.2.0 && git push origin v0.2.0
# CI builds + pushes images, then run deploy.sh on VPS
```

---

## Observability

Prometheus scrapes `/actuator/prometheus` on api-gateway every 15s.

**Alert rules** (`infra/monitoring/prometheus-rules.yaml`):

| Alert | Threshold | Severity |
|-------|-----------|----------|
| `ApiGatewayDown` | unreachable for 2 min | critical |
| `HighErrorRate` | 5xx > 1% over 5 min | critical |
| `P95LatencyHigh` | p95 > 2s over 10 min | warning |
| `PostgresDown` | unreachable for 1 min | critical |
| `RedisDown` | unreachable for 1 min | critical |
| `TrustListStale` | LOTL not refreshed in 2h | warning |
| `WebhookDeadLetterGrowing` | > 10 dead in 1h | warning |
| `DiskFillingFast` | < 15% free | warning |

Alerts route through Alertmanager → Brevo SMTP. Critical alerts repeat every 1h; others every 4h. Grafana at `https://$DOMAIN/grafana`.

---

## Backup & Recovery

- **RPO**: 24h — nightly `pg_dump` at 03:00 UTC → S3-compatible storage
- **RTO**: ~30 min — download + restore + Flyway validate
- Manual backup: `bash infra/scripts/backup-pg.sh`
- Restore: `bash infra/scripts/restore-pg.sh <timestamp>`
- Full procedure: `docs/runbook-backups.md`

---

## Operational Runbooks

| Runbook | Contents |
|---------|---------|
| `docs/runbook.md` | Service map, triage commands, common issues table, SLO thresholds, rollback |
| `docs/runbook-incidents.md` | 7 playbooks: API down, DB saturation, billing dispute, webhook storm, LOTL stale, security incident, data restore |
| `docs/runbook-rotation.md` | Rotation procedures for 9 secrets (JWT key, Stripe, Brevo, Postgres, Redis…) |
| `docs/runbook-backups.md` | Backup/restore commands, RPO/RTO, S3 lifecycle policy |

---

## Pricing

| Plan | Verifications/month | Price | Overage |
|------|---------------------|-------|---------|
| Starter | 1,000 | €149/mo | €0.20/verification |
| Growth | 10,000 | €499/mo | €0.10/verification |
| Scale | 100,000 | €1,499/mo | €0.05/verification |
| Enterprise | Custom | Custom | Negotiated |
| Sovereign Add-on | +€500/mo on Scale+ | OVHcloud infra | Same rates |

Quota warnings sent by email at 80% and 100%. Trust anchor revocation alerts sent to Growth+ tenants. Billing via Stripe metered subscriptions with daily usage record sync.

---

## Roadmap

| Version | Status | Scope |
|---------|--------|-------|
| `v0.1.0-mvp` | ✅ shipped | Commission-compliant API, SD-JWT + mDoc, multi-tenant RLS, webhooks, phase gate |
| `v0.2.0-saas-core` | **Current** | Dashboard, Stripe billing, quota alerts, LOTL revocation, ARF conformance tool, Sentry, Alertmanager, runbooks, production deploy pipeline |
| `v1.0.0` | Planned | Production GA, annual invoice billing, multi-user RBAC, compliance certificate PDF, browser sandbox wallet, JS embed widget |
