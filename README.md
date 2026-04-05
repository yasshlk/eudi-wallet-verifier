# EUDI Wallet Verifier

B2B REST API for eIDAS 2.0 credential verification. Implements the [EU Commission Verifier Endpoint](https://github.com/eu-digital-identity-wallet) specification over OpenID4VP with SD-JWT VC and ISO 18013-5 mDoc support.

## Tech Stack

| Component | Version |
|-----------|---------|
| Java | 21 LTS |
| Spring Boot | 3.4.1 |
| PostgreSQL | 16 |
| Redis | 7 |
| Nimbus JOSE+JWT | 9.40 |
| CBOR (upokecenter) | 4.5.6 |
| Bucket4j | 0.12.10 |
| Springdoc OpenAPI | 2.7.0 |
| JaCoCo | 0.8.12 (80% gate) |

---

## Project Structure

```
├── pom.xml                       Parent BOM (Spring Boot 3.4.1, Java 21)
│
├── verifier-core/                Pure Java — zero Spring dependency
│   ├── protocol/
│   │   ├── VpTokenHandler<T>     Dispatch interface per credential format
│   │   ├── VpTokenDispatcher     Format detection + routing
│   │   ├── TrustedIssuerRegistry Interface for issuer trust lookup
│   │   └── VpTokenParseException
│   ├── credential/
│   │   ├── SdJwtVpHandler        SD-JWT VC: parse → algo check → sig → expiry → trust → disclosures
│   │   └── MdocVpHandler         mDoc: CBOR decode → MSO → validity → trust → device auth
│   ├── model/
│   │   ├── VerificationRequest
│   │   └── VerificationResult
│   └── cache/
│       └── CaffeineTrustedIssuerRegistry   1000 entries, 72h TTL, 24h refresh, fail-open
│
├── api-gateway/                  Spring Boot REST API
│   ├── controller/
│   │   ├── PresentationController   /ui/presentations (v1 + v2), wallet response, events
│   │   └── UtilityController        /utilities/validations/*, /utilities/process/*
│   ├── model/                       20 DTOs + 8 enums (matches commission OpenAPI spec)
│   ├── service/
│   │   ├── PresentationService      Transaction lifecycle, tenant auth, quota
│   │   ├── UtilityService           Standalone validation/processing
│   │   └── QuotaService             Redis INCR monthly counters
│   ├── security/
│   │   ├── ApiKeyResolver           SHA-256 hash lookup, constant-time compare
│   │   └── TenantContext            Tenant ID, plan, quota limit
│   ├── webhook/
│   │   ├── WebhookDeliveryService   5-retry exponential backoff, HMAC-SHA256
│   │   └── WebhookUrlValidator      SSRF blocklist (RFC1918, loopback, link-local, metadata)
│   ├── config/
│   │   ├── OpenApiConfig            Swagger/OpenAPI metadata
│   │   ├── SwaggerProfileConfig     Boots without DB/Redis for API doc browsing
│   │   └── GlobalExceptionHandler
│   └── resources/
│       ├── application.yml
│       ├── application-swagger.yml
│       └── db/migration/            V001–V008 Flyway migrations
│
├── dashboard/                    React SPA (Phase 2 — stub)
│
└── infra/
    ├── docker/
    │   ├── docker-compose.yml    Postgres 16 + Redis 7 + API Gateway
    │   └── Dockerfile            Multi-stage (maven:3.9-temurin-21 → temurin:21-jre, ZGC)
    ├── k8s/                      EKS eu-west-3 manifests (Phase 2)
    ├── monitoring/               Prometheus + Grafana (Phase 2)
    └── supervisor-v1.sh          Phase gate enforcer (6 checks)
```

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

Flyway runs V001–V008 automatically on startup.

### Swagger UI (no DB required)

```bash
mvn spring-boot:run -pl api-gateway -Dspring-boot.run.profiles=swagger
# → http://localhost:8080/swagger-ui.html
```

### Environment Variables

| Variable | Default | Required |
|----------|---------|----------|
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/eudi_verifier` | For full mode |
| `DATABASE_USER` | `eudi` | For full mode |
| `DATABASE_PASSWORD` | `eudi` | For full mode |
| `REDIS_HOST` | `localhost` | For full mode |
| `REDIS_PORT` | `6379` | For full mode |
| `SPRING_PROFILES_ACTIVE` | — | Set `swagger` for docs-only mode |

---

## API Endpoints

Matches the [official EU Commission Verifier Endpoint OpenAPI spec](https://github.com/eu-digital-identity-wallet).

### Verifier API (`/ui/presentations`)

| Method | Path | Operation |
|--------|------|-----------|
| `POST` | `/ui/presentations` | Initialize transaction (v1) — returns `TransactionByValue` or `TransactionByReference` |
| `POST` | `/ui/presentations/v2` | Initialize transaction (v2) — adds `authorization_request_uri` for same-device flow |
| `GET` | `/ui/presentations/{transactionId}` | Get wallet response — returns `VpTokenWalletResponse` or `ErrorWalletResponse` |
| `GET` | `/ui/presentations/{transactionId}/events` | Get transaction event log |

All require `X-API-Key` header.

### Utility API (`/utilities`)

| Method | Path | Operation |
|--------|------|-----------|
| `POST` | `/utilities/validations/msoMdoc/deviceResponse` | Validate MSO MDoc DeviceResponse (form-urlencoded) |
| `POST` | `/utilities/validations/sdJwtVc` | Validate SD-JWT VC with nonce + optional issuer chain |
| `POST` | `/utilities/process/sdJwtVc` | Process SD-JWT VC payload (disclosures only, no validation) |
| `GET` | `/utilities/attestationClassifications` | Get configured attestation classifications |

No auth required.

### Key Request/Response Shapes

**InitTransaction** (POST body):

```json
{
  "dcql_query": { "credentials": [...] },
  "nonce": "uuid",
  "jar_mode": "by_value | by_reference",
  "response_mode": "direct_post | direct_post.jwt",
  "request_uri_method": "get | post | post_get",
  "profile": "openid4vp | haip",
  "wallet_response_redirect_uri_template": "https://...",
  "transaction_data": [{ "type": "...", "credential_ids": [...] }],
  "issuer_chain": "-----BEGIN CERTIFICATE-----\n..."
}
```

Required fields: `dcql_query`, `nonce`.

**TransactionByReference** (response):

```json
{
  "transaction_id": "...",
  "client_id": "...",
  "request_uri": "/wallet/request.jwt/...",
  "request_uri_method": "get"
}
```

---

## Database Schema

8 Flyway migrations. RLS enabled on session/result tables.

```
tenants (PK: id UUID)
 ├── name, plan, monthly_quota, created_at
 │
 ├──< api_keys (FK: tenant_id)
 │     key_hash (SHA-256), prefix, revoked_at
 │
 ├──< verification_sessions (FK: tenant_id) [RLS]
 │     transaction_id, state, nonce, dcql_query (JSONB), jar_mode, expires_at
 │     │
 │     ├──< verification_results (FK: session_id) [RLS]
 │     │     verified, format, disclosed_claims (JSONB), failure_reason
 │     │
 │     └──< webhook_deliveries (FK: session_id)
 │           url, attempt, status_code, next_retry_at
 │
 ├──< audit_log [RLS, append-only]
 │     action, resource_type, detail (JSONB)
 │     App user: INSERT + SELECT only (no UPDATE/DELETE)
 │
 └──< quota_counters (FK: tenant_id)
       year_month, count, limit
```

**RLS policies**: `tenant_isolation_sessions`, `tenant_isolation_results`
**Tenant binding**: `SET LOCAL app.current_tenant_id = '{uuid}'` per request via PgBouncer transaction mode.

---

## Verification Engine

Format detection in `VpTokenDispatcher`:

| Signal | Format |
|--------|--------|
| Contains `~` (tilde) | SD-JWT VC |
| Starts with `0xa2` or `0xd2` (CBOR tag) | mDoc ISO 18013-5 |

### SD-JWT VC Pipeline (`SdJwtVpHandler`)

1. **Algorithm check** — ES256 / ES384 only. Rejects `alg:none` at parse, RS256 at algo check.
2. **Signature verify** — ECDSAVerifier with issuer's public key
3. **Expiry check** — `exp` claim vs current time
4. **Issuer trust** — Lookup in `TrustedIssuerRegistry` (Caffeine-backed)
5. **Disclosure extraction** — Decode tilde-delimited selective disclosures

### mDoc Pipeline (`MdocVpHandler`)

1. **CBOR decode** — Parse DeviceResponse
2. **MSO verify** — COSE_Sign1 signature on Mobile Security Object
3. **ValidityInfo** — Check not expired
4. **Issuer trust** — X5C chain validation against trusted list
5. **DocType match** — Verify document type matches request
6. **Device auth** — MAC or ECDSA proving device possession

### Security Constraints

| Constraint | Enforcement |
|------------|-------------|
| JWS allowlist | ES256 + ES384 only |
| SSRF blocklist | RFC1918, 127.x, 169.254.x, localhost, non-HTTPS |
| Webhook integrity | HMAC-SHA256: `X-EUDI-Signature: t={ts},v1={hmac}`, 300s replay window |
| Data minimization | Raw VP tokens never persisted (RGPD Art. 25) |
| Tenant isolation | PostgreSQL RLS + API key → tenant_id binding |
| Audit immutability | App user cannot UPDATE or DELETE audit_log rows |

---

## Testing

### Run All Tests

```bash
mvn verify -pl verifier-core,api-gateway -am
```

### Phase Gate (6 checks)

```bash
bash infra/supervisor-v1.sh
```

| Gate | Check |
|------|-------|
| 0 | Maven build succeeds |
| 1 | JaCoCo line coverage ≥ 80% on verifier-core |
| 2 | `TenantIsolationTest` passes |
| 3 | `WebhookSsrfBlocklistTest` passes |
| 4 | `JwsAlgorithmAllowlistTest` passes |
| 5 | `ArfConformanceSmokeTest` passes |

### Key Test Classes

| Test | Module | What It Covers |
|------|--------|----------------|
| `ArfConformanceSmokeTest` | verifier-core | SD-JWT happy path, expired, untrusted issuer, wrong key, unsupported format, disclosed claims shape |
| `JwsAlgorithmAllowlistTest` | verifier-core | ES256 accepted, ES384 accepted, RS256 rejected, alg:none rejected |
| `TenantIsolationTest` | api-gateway | Unknown key rejected, cross-tenant access returns empty, null/revoked key rejected, quota enforced |
| `WebhookSsrfBlocklistTest` | api-gateway | 13 blocked URL patterns + parameterized test across all RFC1918 ranges |

---

## CI/CD

GitHub Actions (`.github/workflows/ci.yml`):

```
trigger: push to main, pull requests
services: postgres:16 + redis:7
steps:
  1. mvn verify -pl verifier-core,api-gateway -am
  2. bash infra/supervisor-v1.sh
```

---

## Docker

### Development

```bash
docker compose -f infra/docker/docker-compose.yml up
```

Starts postgres + redis + api-gateway. API available at `:8080`.

### Production Image

```dockerfile
# Build stage: maven:3.9.6-eclipse-temurin-21-alpine
# Runtime: eclipse-temurin:21-jre-alpine
# JVM flags: -XX:+UseZGC -XX:MaxRAMPercentage=75
# Port: 8080
```

---

## Module Ownership

| Module | Owner | Others |
|--------|-------|--------|
| `verifier-core/` | core-verifier-dev | Read-only |
| `api-gateway/` | api-gateway-dev | Read-only |
| `dashboard/` | dashboard-dev | Read-only |
| `infra/` | devops + monitoring | Read-only |
| `docs/reports/` | Test agents | Each owns their file |

---

## Phases

| Version | Phase | Status |
|---------|-------|--------|
| `v0.1.0-mvp` | Core: Commission-compliant API, SD-JWT + mDoc, multi-tenant, webhooks, phase gate | **Current** |
| `v0.2.0-saas-core` | Dashboard (5 screens), Prometheus/Grafana, K8s, DORA pack, pen test | Next |
| `v1.0.0` | Production GA: full ARF conformance, sovereign option, SLA | Planned |
