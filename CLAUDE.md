# EUDI Wallet Verifier SaaS — Claude Code Orchestration

## Project Context

B2B SaaS REST API that verifies eIDAS 2.0 credentials (OpenID4VP, SD-JWT VC, ISO 18013-5 mDoc)
for French banks and regulated entities. Java 21 / Maven multi-module / Spring Boot 3.4.x.

**Authoritative plan:** `docs/plans/AGENT-AUTOMATION-PLAN.md`
**Current phase:** Track in `docs/plans/SUPERVISOR-LOG.md`

---

## Skill Routing

When the user's request matches a skill, invoke the Skill tool as the FIRST action.
Do NOT answer directly, do NOT spawn agents first. Skills run BEFORE agents.

| Trigger | Skill to invoke |
|---------|----------------|
| Architecture review, technical decisions, design tradeoffs | `plan-eng-review` |
| CEO-level strategy, business model, market positioning | `plan-ceo-review` |
| Ship, create PR, push to remote, release | `ship` |
| Bug, error, "why is this broken", exception, stacktrace | `investigate` |
| QA, test the system, find issues, smoke test | `qa` |
| Code review, check the diff, review implementation | `review` |
| Update docs, write documentation after shipping | `document-release` |
| Weekly retro, what did we ship | `retro` |
| Design system, visual direction, brand | `design-consultation` |
| Architecture review (explicit request) | `plan-eng-review` |
| Save progress, checkpoint, resume later | `checkpoint` |
| Code quality, health check, technical debt | `health` |

---

## Agent Routing

After any required skill has run, dispatch the right agent(s).
All agents are defined in `.claude/agents/`. Match the task to the tier.

### Tier 0 — Supervisor (Phase Gate Enforcer)

**Always invoke `@supervisor` when:**
- User says "check phase gate", "is Phase N done", "run the gate"
- Before tagging any release (`v0.1.0-mvp`, `v0.2.0-saas-core`, `v1.0.0`)
- When any agent reports a blocker or failure
- At the start of each new phase to confirm previous phase is closed

```
@supervisor run Phase Gate 1
@supervisor check project status
@supervisor what is blocking Phase 2?
```

### Tier 1 — Strategic (invoke before any Phase 1 or 2 dev work starts)

| Agent | Invoke when |
|-------|------------|
| `business-analyst` | Translating eIDAS/ARF regulations into acceptance criteria, user stories US-01 to US-10, ARF spec watch, any "what does the regulation require" question |
| `architect` | Module structure decisions, API contract design, Java library selection (SD-JWT/mDoc), any architectural question before implementation |
| `security-analyst` | Threat model, JWS allowlist design, signing key strategy, RGPD/DORA compliance gaps, PASSI pentest scope planning |

### Tier 2 — Development (the builders — invoke for actual code)

| Agent | Module | Invoke when |
|-------|--------|------------|
| `core-verifier-dev` | `verifier-core/` | OpenID4VP flow, SD-JWT VC parsing, mDoc CBOR decoding, DCQL evaluation, Caffeine trust cache — anything with NO Spring dependency |
| `api-gateway-dev` | `api-gateway/` | Spring Boot REST endpoints, multi-tenant RLS auth, Bucket4j rate limiting, Redis quota, webhook 5-retry delivery, Flyway V001–V008 migrations |
| `dashboard-dev` | `dashboard/` | React SPA (Phase 2+): tenant overview, verification log, API key management, webhook config, ACPR audit export UI |

### Tier 3 — Testing (invoke after Tier 2 is done, before Phase Gate)

| Agent | Output | Invoke when |
|-------|--------|------------|
| `security-pen-tester` | `docs/reports/security-report.md` | Zero CRITICAL/HIGH required for Phase Gate 2. Tests nonce replay, VP forgery, tenant isolation, SSRF, timing attacks |
| `arf-conformance-tester` | `docs/reports/conformance-report.md` | All 10 ARF test vectors (VC-01 to VC-10) must pass before any release tag |
| `integration-tester` | `docs/reports/integration-report.md` | E2E flows: happy path, user cancel, session expire, multi-tenant, sandbox vs prod, webhook retry |
| `performance-tester` | `docs/reports/perf-report.md` | k6 load test: 100 VUs, 10 min, p95 < 2s. All 8 Prometheus SLO metrics verified |

### Tier 4 — Infrastructure & Release (run in parallel with Tier 2)

| Agent | Output | Invoke when |
|-------|--------|------------|
| `devops` | `infra/` | Docker Compose, GitHub Actions CI, K8s manifests (EKS eu-west-3 / OVHcloud), Flyway scripts |
| `monitoring` | `infra/monitoring/` | Prometheus alerting rules, Grafana dashboard JSON, post-deploy canary script, all 8 SLO metrics |
| `delivery-manager` | `CHANGELOG.md`, release tags | CHANGELOG entries, proprietary license header check, phase release checklists, DORA evidence pack, git tags |

---

## Phase Dispatch Plans

Use these when the user says "build Phase N" or "start Phase N":

### Phase 1 — MVP Core (Weeks 1–4)

**Step 1 — Strategy gates (sequential)**
```
1. Invoke plan-eng-review skill (lock architecture)
2. @business-analyst → produce requirements.md with US-01 to US-09
3. @architect → produce architecture.md (module layout, VpTokenHandler<T>, API contract)
4. @security-analyst → produce threat-model.md (JWS allowlist, SSRF blocklist, key strategy)
```

**Step 2 — Build (parallel: all 3 at once)**
```
Dispatch simultaneously:
- @core-verifier-dev → implement verifier-core/ (VpTokenHandler, SdJwtVpHandler, MdocVpHandler, Caffeine cache)
- @api-gateway-dev → implement api-gateway/ (REST API, RLS, Bucket4j, webhooks, Flyway)
- @devops → build infra/ (Docker Compose, GitHub Actions CI, Flyway scripts V001–V008)
```

**Step 3 — Phase Gate**
```
@supervisor run Phase Gate 1
→ Must pass: jacoco 80%, TenantIsolationTest, WebhookSsrfBlocklistTest,
             JwsAlgorithmAllowlistTest, ArfConformanceSmokeTest, Flyway migrations
```

**Step 4 — Release**
```
@delivery-manager tag v0.1.0-mvp
→ After ALL Phase Gate 1 items checked
```

---

### Phase 2 — SaaS Core (Weeks 5–10)

**Step 1 — Dashboard + Monitoring (parallel)**
```
Dispatch simultaneously:
- @dashboard-dev → 5 screens: Tenant Overview, Verification Log, Result Detail, API Keys, Webhook Config
- @monitoring → Prometheus rules + Grafana dashboard + canary script
- @devops → K8s manifests (HPA, PgBouncer sidecar, EKS eu-west-3)
```

**Step 2 — Testing gauntlet (parallel)**
```
Dispatch simultaneously:
- @security-pen-tester → security-report.md (zero CRITICAL/HIGH required)
- @arf-conformance-tester → conformance-report.md (10/10 test vectors)
- @integration-tester → integration-report.md (6 E2E flows)
- @performance-tester → perf-report.md (p95 < 2s under 100 VUs)
```

**Step 3 — Phase Gate**
```
@supervisor run Phase Gate 2
→ Must pass: all 8 SLO metrics live, canary check passing, DORA evidence pack ready,
             zero CRITICAL security findings, dashboard deployed in staging
```

**Step 4 — Release**
```
@delivery-manager tag v0.2.0-saas-core
@delivery-manager prepare DORA evidence pack in docs/releases/v0.2.0-dora-evidence/
```

---

### Phase 3 — Production GA

```
@supervisor run Phase Gate 3
@delivery-manager tag v1.0.0
```

---

## Parallel vs Sequential Rules

**Run in PARALLEL** (same message, multiple agents):
- All Tier 2 development agents (they own different Maven modules — zero conflicts)
- All Tier 3 testing agents (read-only, independent reports)
- `devops` + `monitoring` always run together (both own `infra/`)

**Run SEQUENTIALLY** (wait for result before next):
- Tier 1 agents must finish BEFORE Tier 2 starts (architecture must exist before building)
- `@supervisor` gate must PASS before `@delivery-manager` creates a release tag
- `@security-pen-tester` findings must be RESOLVED before `v0.2.0-saas-core` is tagged

**Example — correct parallel dispatch:**
```
"Dispatch core-verifier-dev, api-gateway-dev, and devops in parallel.
core-verifier-dev owns verifier-core/, api-gateway-dev owns api-gateway/,
devops owns infra/. They should not touch each other's modules."
```

---

## Supervisor: How to Read Its Output

The supervisor outputs one of:

```
✅ PHASE GATE N: CLEAR
All checks passed. Ready to proceed to Phase N+1.
```

```
❌ PHASE GATE N: BLOCKED
Failing checks:
- [ ] jacoco coverage 72% (need 80%) — owner: core-verifier-dev
- [ ] TenantIsolationTest FAIL — owner: api-gateway-dev
Next: Fix these before re-running the gate.
```

When the gate is BLOCKED, dispatch the named owner agent to fix it, then re-run `@supervisor`.

---

## Module Ownership (Conflict Prevention)

| Module | Owner agent | Other agents: hands off |
|--------|------------|------------------------|
| `verifier-core/` | `core-verifier-dev` | Everyone else reads only |
| `api-gateway/` | `api-gateway-dev` | Everyone else reads only |
| `dashboard/` | `dashboard-dev` | Everyone else reads only |
| `infra/` | `devops` + `monitoring` | Everyone else reads only |
| `docs/reports/` | Tier 3 test agents | Each owns their own file |
| `CHANGELOG.md` | `delivery-manager` | No other agent edits this |
| `.claude/agents/` | Human only | No agent edits agent files |

---

## Key Technical Constraints (all agents must respect)

- **Never store raw VP tokens** — RGPD privacy-by-design, enforced at DB level
- **JWS allowlist:** ES256/ES384 only — `alg:none` rejected, RS256 rejected
- **Webhook SSRF blocklist:** RFC1918 + loopback + cloud metadata (169.254.169.254)
- **jacoco gate:** 80% minimum on `verifier-core/` — `haltOnFailure=true`
- **Proprietary license header** on every Java file, SQL migration, and shell script
- **Flyway only** for schema changes — no raw `ALTER TABLE` outside migrations
- **PgBouncer transaction mode** — `SET LOCAL app.current_tenant_id` per request
- **Spring Boot version:** 3.4.x — pinned in parent BOM, no agent may bump this

---

## Pricing Reference (authoritative — do not use stale values)

| Plan | Verifications/month | Price | Overage |
|------|---------------------|-------|---------|
| Starter | 1,000 | €149/mo | €0.20/verification |
| Growth | 10,000 | €499/mo | €0.10/verification |
| Scale | 100,000 | €1,499/mo | €0.05/verification |
| Enterprise | Custom | Custom | Negotiated |
| Sovereign Add-on | +€500/mo on Scale+ | OVHcloud infra included | Same rates |

---

## Quick Reference

```
Start fresh:         /plan-eng-review → @architect → @business-analyst → @security-analyst
Build Phase 1:       @core-verifier-dev + @api-gateway-dev + @devops (parallel)
Check progress:      @supervisor
Fix a bug:           /investigate → @[owner-agent]
Ship a release:      @supervisor gate → @delivery-manager tag
Pentest:             @security-pen-tester
Load test:           @performance-tester
E2E test:            @integration-tester
ARF compliance:      @arf-conformance-tester
```
