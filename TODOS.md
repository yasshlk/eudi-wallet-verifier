# EUDI Wallet Verifier — TODOS

Deferred work captured during plan-eng-review (2026-04-03). Each item has context to survive a 3-month gap.

---

## TODO-001: Session Expiry Tests

**What:** Add `SessionExpiryTest.java` in `api-gateway/` (Testcontainers) covering two cases:
1. Wallet never scans the QR → session expires after 5 minutes → subsequent GET returns `SESSION_EXPIRED` (not 404)
2. `pg_cron` cleanup job (V008 migration) actually deletes expired rows from `verification_sessions`

**Why:** Without this, the session table grows unbounded. Also, a wallet that scans a stale QR code must get a clear error, not a misleading HTTP 404. Banks will hit this during integration testing.

**Pros:** Closes an obvious production reliability gap. V008 migration (pg_cron) is untested otherwise.

**Cons:** Requires Testcontainers PostgreSQL with pg_cron extension available. May need a custom Docker image.

**Context:** `verification_sessions.expires_at` is indexed (`idx_vs_expires`). The cleanup job is `V008__pg_cron_cleanup.sql`. The api-gateway-dev agent has Testcontainers already in scope for `TenantIsolationTest` — adding this test reuses that setup.

**Depends on:** api-gateway-dev completing Flyway V008 migration.

---

## TODO-002: HTTP 402 Quota Exceeded Test

**What:** Add `QuotaExceededTest.java` in `api-gateway/`. Exhaust the tenant's monthly quota in Redis (`INCR` to limit), then verify the next `POST /v1/verifications` returns HTTP 402 with error code `TENANT_QUOTA_EXCEEDED` and the correct error envelope.

**Why:** Banks will test quota enforcement during procurement. A silent bypass (request succeeds without incrementing quota) is a billing bug. The 402 path is in the plan but has no test coverage.

**Pros:** Catches any off-by-one in the quota threshold check. Verifies the error envelope shape matches the API contract.

**Cons:** Needs Redis Testcontainers (already in `RateLimitingTest` — reuse that setup).

**Context:** Quota key pattern is `quota:{tenant_id}:{YYYY}:{MM}`. The `QuotaService` does `INCR` atomically in Redis and syncs to Postgres every 5 min. The 402 check happens before the verification flow starts.

**Depends on:** QuotaService implementation.

---

## TODO-003: Delivery-Time Webhook SSRF Test

**What:** Extend `WebhookSsrfBlocklistTest.java` with a DNS-rebinding test case: register a webhook URL that resolves to a valid external IP at registration time, then have the mock DNS resolver return `169.254.169.254` (cloud metadata endpoint) at delivery time. Verify that delivery is blocked.

**Why:** DNS rebinding is the most realistic SSRF vector for webhook endpoints. Registration-only IP validation is insufficient — the DNS record can change between registration and the delivery attempt 2 hours later (exponential backoff). The plan says "validate at registration AND delivery" but no test enforces this.

**Pros:** Closes the most dangerous real-world SSRF attack surface. Required before Phase Gate 2 security report (zero CRITICAL/HIGH required).

**Cons:** Requires a mock DNS resolver injectable into `WebhookDispatcher` (adds a seam to the implementation). Moderate implementation complexity.

**Context:** The `WebhookSsrfValidator.java` class validates URLs. The retry schedule is: immediate → 30s → 5min → 30min → 2h. An attacker has up to 2 hours to switch the DNS record. The cloud metadata endpoint `169.254.169.254` and `fd00:ec2::254` must both be blocked.

**Depends on:** WebhookDispatcher implementation, injectable DNS resolver seam.
