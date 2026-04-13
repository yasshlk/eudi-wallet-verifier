# Changelog

All notable changes to the EUDI Wallet Verifier SaaS project are documented here.

This file follows the [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) format.
This project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

---

## [0.1.0-mvp] - 2026-04-13

Initial MVP release of the EUDI Wallet Verifier SaaS platform for French banks.
Supports eIDAS 2.0 credential verification via OpenID4VP, SD-JWT VC, and ISO 18013-5 mDoc.

### Added

#### Backend — OpenID4VP Verification Flow

- QR code generation: JAR signed with ES256, ZXing 300×300 PNG encoded as base64, HMAC-SHA256 state parameter
- `POST /verify/callback/{transactionId}` wallet callback controller with 302 redirect and structured error responses (400 / 404 / 410 / 422)
- `GET /verify/request/{transactionId}` request-object endpoint returning `application/oauth-authz-req+jwt`

#### Backend — Trust Infrastructure

- EU LOTL trust list service: fetches EC LOTL XML, verifies XMLDSig signatures, guards against XXE injection, upserts records to `trust_list` table
- Fallback DID entries for France, Germany, and Italy when LOTL fetch is unavailable

#### Backend — Multi-Tenancy and API Key Management

- Multi-tenant row-level security via PostgreSQL `SET LOCAL app.current_tenant_id` and `TenantContext` ThreadLocal
- API key authentication via `X-API-Key` header with `ApiKeyResolver` and environment detection (`sk_live_` / `sk_test_` prefixes)
- SHA-256 hashed key storage; sandbox keys bypass quota enforcement

#### Backend — Self-Serve Tenant Registration

- `POST /tenants/register` endpoint: SHA-256 hashed key, `sk_live_` prefix, Stripe onboarding, Brevo welcome email
- No PII logged at any stage of the registration or email flow

#### Backend — Billing and Quota

- Quota enforcement `@Aspect`: meters `/v1/verifications/` calls, inserts `billing_events`, bypasses quota in sandbox mode
- Stripe metered billing integration (stripe-java 25.3.0): `@Async` meter events, `invoice.payment_failed` webhook handler
- Brevo transactional email service (API v3): welcome email and payment-failure notification

#### Backend — Sandbox Mode

- Flyway migration V016 adds `environment` column to tenant/key tables
- `SandboxController` with four deterministic scenarios: success, expired, tampered, timeout
- Sandbox sessions visible in dashboard; quota enforcement fully bypassed for `sk_test_` keys

#### Backend — Webhook Delivery

- Reliable webhook delivery with 5-retry exponential backoff
- SSRF blocklist covering RFC 1918 private ranges and `169.254.169.254` link-local address
- `WebhookUrlValidator` enforced before any outbound delivery attempt

#### Backend — Database

- Flyway migrations V001–V016 covering tenants, API keys, trust list, billing events, verification log, sandbox sessions, and RLS policies

#### Backend — Test Suite

- 124 passing tests (JUnit 5, Mockito, Testcontainers PostgreSQL)
- `TenantIsolationTest` verifying row-level security boundaries

#### Dashboard — React 18 SPA

- Overview screen: 4 KPI tiles, daily activity chart, quota progress bar, top claim types breakdown
- API Keys screen: list, create, and revoke keys with live `sk_live_` / `sk_test_` prefix display
- Verification Log: 87 mock records with filters by status, credential type, and date range
- Webhook Config screen: endpoint URL management and delivery history
- Billing screen: plan widget, per-unit cost breakdown, daily usage chart, invoice table
- Sandbox screen: test-session table with per-session simulation of the four scenarios
- Admin panel: tenant list with search, filter, and suspend actions; tenant detail view with four tabs; usage overview
- Admin authentication: SHA-256 key hash computed client-side via `crypto.subtle`, persisted in `sessionStorage`

### Changed

- No prior release; all items above are net-new for v0.1.0-mvp.

### Security

- XXE protection on all XML parsing paths (EU LOTL ingestion)
- XMLDSig signature verification before trusting any LOTL response
- SSRF blocklist (`WebhookUrlValidator`) blocking RFC 1918 and link-local ranges for outbound webhook calls
- SHA-256 hashing of API keys at rest; plaintext never stored or logged
- No PII in application logs (email addresses, tenant identifiers excluded from all log statements)
- HMAC-SHA256 state parameter on OpenID4VP authorization requests to prevent CSRF
- Admin credentials verified with `crypto.subtle` SHA-256; never stored in `localStorage`

### Infrastructure

- JaCoCo line-coverage gate ≥ 80% enforced on `verifier-core/` module
- Testcontainers-based integration tests for PostgreSQL (RLS and migration correctness)
- Stripe and Brevo integrations kept behind service interfaces for test isolation
- Async billing event dispatch to avoid latency impact on the verification hot path

---

[Unreleased]: https://github.com/example/eudi-wallet/compare/v0.1.0-mvp...HEAD
[0.1.0-mvp]: https://github.com/example/eudi-wallet/releases/tag/v0.1.0-mvp
