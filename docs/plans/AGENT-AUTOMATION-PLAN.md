<!-- /autoplan restore point: /Users/yassine/.gstack/projects/eudi-wallet/main-autoplan-restore-20260402-223714.md -->
# EUDI Wallet Verifier — Multi-Agent Automation Plan

> Project: EUDI Wallet Verifier SaaS
> Branch: main
> Date: 2026-04-02
> Status: CONFIRMED constraints — Java 21 / Maven / Proprietary

---

## Problem Statement

Building the EUDI Wallet Verifier SaaS requires coordinating work across:
regulatory compliance, architecture, Java backend development, frontend,
security, DevOps, QA, performance testing, ARF conformance, and delivery.

**Stack constraints (confirmed):**
- Language: **Java 21** exclusively — no Kotlin
- Build: **Maven** exclusively — no Gradle
- License: **Proprietary** — closed source, private repositories
- The EU Commission fork (`eudi-srv-verifier-endpoint`, Kotlin/Gradle) is used
  as a **reference spec only** — we implement OpenID4VP/SD-JWT/mDoc natively in Java

A single-agent or manual approach will miss cross-cutting concerns, create
bottlenecks, and fail to enforce phase gates. The solution: a supervised
multi-agent pipeline where each agent owns a clear domain, produces verifiable
outputs, and passes work through a Supervisor that enforces quality gates
before the next phase begins.

---

## Premises

1. The project will follow the 3-phase roadmap from eudi.md (MVP → SaaS Core → Production)
2. **Stack is Java 21 + Maven exclusively — no Kotlin, no Gradle**
3. **Project is proprietary — closed source, private repositories, no public release**
4. The EU Commission's `eudi-srv-verifier-endpoint` is a **reference implementation only** — we port OpenID4VP/SD-JWT/mDoc to Java from spec, using the fork as a correctness reference
5. Each agent maps to exactly one domain — no agent does two jobs
6. The Supervisor Agent is the single source of truth for phase gates and progress
7. Agents communicate via shared artifacts (specs, PRs, test reports) not direct calls
8. Claude Code + Anthropic Agent SDK is the runtime for all agents

---

## Agent Roster

### Tier 1 — Strategy & Design (run first, unblock everyone else)

| Agent | Skill | Owns | Output |
|---|---|---|---|
| **Business Analyst** | `superpowers:brainstorming` | eIDAS/ARF requirements → acceptance criteria | `docs/specs/requirements.md` |
| **Architect** | `plan-eng-review` + `autoplan` | System design, API contracts, data models | `docs/specs/architecture.md` |
| **Security Analyst** | `cso` | Threat model, compliance gaps, signing strategy | `docs/specs/threat-model.md` |

### Tier 2 — Development (parallel after Tier 1 artifacts are ready)

| Agent | Skill | Owns | Output |
|---|---|---|---|
| **Core Verifier Dev** | `superpowers:executing-plans` | Native Java 21 port of OpenID4VP/SD-JWT/mDoc/DCQL verifier (Maven, Spring Boot 3) | `/verifier-core/` |
| **API Gateway Dev** | `superpowers:executing-plans` | Multi-tenant REST API layer (Java 21 / Spring Boot 3 / Maven) | `/api-gateway/` |
| **Dashboard Dev** | `frontend-design:frontend-design` | Admin UI (tenant config, logs, results) | `/dashboard/` |

### Tier 3 — Quality & Validation (run after each dev increment)

| Agent | Skill | Owns | Output |
|---|---|---|---|
| **Security Pen Tester** | `cso` | OpenID4VP attack surface, JAR signing, session hijack | `docs/reports/security-report.md` |
| **ARF Conformance Tester** | `qa` | EUDI Conformance Test Suite runs, ARF compliance gaps | `docs/reports/conformance-report.md` |
| **Integration Tester** | `qa` | E2E flows with reference wallets (Android/iOS) | `docs/reports/integration-report.md` |
| **Performance Tester** | `benchmark` | Load tests, SLA validation (latency p95, throughput) | `docs/reports/perf-report.md` |

### Tier 4 — Operations & Delivery

| Agent | Skill | Owns | Output |
|---|---|---|---|
| **DevOps** | `setup-deploy` | Docker Compose, K8s manifests, CI/CD, TLS | `/infra/` + `.github/workflows/` |
| **Monitoring** | `canary` | Prometheus/Grafana setup, alerting rules, SLOs | `/infra/monitoring/` |
| **Delivery Manager** | `ship` + `document-release` | Release coordination, CHANGELOG, phase gating | `CHANGELOG.md` + release tags |

### Tier 0 — Supervisor (always running)

| Agent | Skill | Owns | Output |
|---|---|---|---|
| **Supervisor** | custom (`anthropic-skills:skill-creator`) | Phase gates, progress tracking, blocker resolution, agent coordination | `SUPERVISOR-LOG.md` |

---

## Agent Interaction Model

```
Supervisor
    │
    ├── Phase Gate 0: Brief + Requirements ready?
    │       └── BA Agent ──────────────────▶ requirements.md
    │       └── Architect Agent ────────────▶ architecture.md
    │       └── Security Analyst ───────────▶ threat-model.md
    │
    ├── Phase Gate 1: Architecture approved?
    │       └── Core Verifier Dev ──────────▶ /verifier-core/ (fork + adapt)
    │       └── API Gateway Dev ────────────▶ /api-gateway/
    │       └── DevOps Agent ───────────────▶ /infra/ (Docker Compose + CI)
    │
    ├── Phase Gate 2: MVP build passing CI?
    │       └── Security Pen Tester ────────▶ security-report.md
    │       └── ARF Conformance Tester ─────▶ conformance-report.md
    │       └── Integration Tester ─────────▶ integration-report.md
    │       └── Performance Tester ─────────▶ perf-report.md
    │
    ├── Phase Gate 3: All QA reports green?
    │       └── Dashboard Dev ──────────────▶ /dashboard/
    │       └── Monitoring Agent ───────────▶ /infra/monitoring/
    │
    └── Phase Gate 4: SaaS Core ready?
            └── Delivery Manager ───────────▶ CHANGELOG + release tag
            └── document-release ───────────▶ updated docs
```

---

## Phase Mapping to Roadmap

### Phase 1 — MVP (Weeks 1-4)

Agents active: BA, Architect, Security Analyst, Core Verifier Dev, API Gateway Dev, DevOps

Gate criteria:
- [ ] Fork deployed locally with Docker Compose + TLS (mkcert setup script included in repo)
- [ ] Full OpenID4VP flow verified with reference wallet + issuer.eudiw.dev
- [ ] Single-tenant REST API working (POST /verifications → QR → webhook)
- [ ] Security Analyst signs off on signing key setup
- [ ] ARF Conformance Tester passes basic flow tests
- [ ] **Webhook URL validation:** block RFC1918 + link-local + loopback ranges (SSRF prevention — Security Analyst deliverable)
- [ ] **Trusted List failover policy:** cache TTL = 72h; on refresh failure serve stale cache + PagerDuty alert; log verifications as "validated against stale list v{date}"
- [ ] **Redis fail policy:** Bucket4j configured fail-open (no verifications blocked during Redis outage) with immediate alert; documented in runbook
- [ ] **DB migrations:** Flyway configured; all schema changes via versioned migrations at `src/main/resources/db/migration/`
- [ ] **Sandbox isolation:** `environment` ENUM (SANDBOX/PRODUCTION) on `tenants` + `api_keys` tables; sandbox tenants excluded from billing counters and ACPR audit export
- [ ] **JWS algorithm allowlist:** verifier only accepts ES256/ES384; `alg: none` and RS256 explicitly rejected (Security Analyst deliverable)

### Phase 2 — SaaS Core (Weeks 5-10)

Agents active: API Gateway Dev, Dashboard Dev, Security Pen Tester,
ARF Conformance Tester, Integration Tester, Performance Tester, Monitoring

Gate criteria:
- [ ] Multi-tenant isolation verified
- [ ] Webhooks + API keys working
- [ ] Dashboard deployed (config + logs + results)
- [ ] SD-JWT + mDoc (mDL) both tested
- [ ] p95 latency < 2s for full verification flow under 100 concurrent users
- [ ] Zero critical findings in security report

### Phase 3 — Production & Scale

Agents active: All, led by Delivery Manager + Monitoring + Security

Gate criteria:
- [ ] Trusted Lists registration initiated (ANSSI France)
- [ ] K8s prod deploy with auto-scaling
- [ ] Canary monitoring live
- [ ] SLA agreement drafted

---

## Supervisor Agent Design

The Supervisor is a persistent agent built with the Anthropic Agent SDK.

```python
# Conceptual — implemented via anthropic-skills:skill-creator
supervisor = SupervisorAgent(
    project="eudi-wallet",
    plan_file="docs/plans/AGENT-AUTOMATION-PLAN.md",
    agents=[ba, architect, security_analyst, core_dev, api_dev,
            dashboard_dev, pen_tester, arf_tester, integration_tester,
            perf_tester, devops, monitoring, delivery],
    gate_strategy="sequential_phases",
    escalation="ask_user_on_blocker"
)
```

Responsibilities:
- Reads each agent's output artifact to verify gate criteria
- Dispatches next-tier agents only when gate passes
- Logs every decision to `SUPERVISOR-LOG.md`
- Escalates blockers to the user via `AskUserQuestion`
- Tracks ARF spec updates (weekly) and notifies BA + Architect

### Supervisor v1 — Bash Gate Checker Skeleton

Phase 1 uses a lightweight bash script. The Agent SDK app is Phase 2.
Script location: `scripts/supervisor-v1.sh`

```bash
#!/usr/bin/env bash
# supervisor-v1.sh — EUDI Wallet Verifier Phase Gate Checker (v1)
# Checks all Phase 1 gate criteria and exits non-zero if any fail.
# Run in CI after each phase increment. Agent SDK supervisor replaces this in Phase 2.

set -euo pipefail

PLAN_FILE="${1:-docs/plans/AGENT-AUTOMATION-PLAN.md}"
LOG_FILE="SUPERVISOR-LOG.md"
PASS=0
FAIL=0

log() { echo "[$(date -u +%Y-%m-%dT%H:%M:%SZ)] $*" | tee -a "$LOG_FILE"; }
gate_pass() { log "✅ PASS: $1"; PASS=$((PASS + 1)); }
gate_fail() { log "❌ FAIL: $1"; FAIL=$((FAIL + 1)); }

log "=== Phase Gate 1 Check — $(date -u) ==="

# Gate 1: Flyway migration files exist
if ls api-gateway/src/main/resources/db/migration/V*.sql 1>/dev/null 2>&1; then
  gate_pass "Flyway migrations present"
else
  gate_fail "No Flyway migrations found at api-gateway/src/main/resources/db/migration/"
fi

# Gate 2: Tenant isolation test passes
if mvn -pl api-gateway test -Dtest=TenantIsolationTest -q 2>/dev/null; then
  gate_pass "TenantIsolationTest passes"
else
  gate_fail "TenantIsolationTest FAILED — multi-tenant data leak risk"
fi

# Gate 3: jacoco coverage gate (80% on verifier-core)
if mvn -pl verifier-core verify -q 2>/dev/null; then
  gate_pass "jacoco 80% coverage gate passed (verifier-core)"
else
  gate_fail "jacoco coverage below 80% in verifier-core"
fi

# Gate 4: SSRF blocklist test
if mvn -pl api-gateway test -Dtest=WebhookSsrfBlocklistTest -q 2>/dev/null; then
  gate_pass "WebhookSsrfBlocklistTest passes"
else
  gate_fail "SSRF blocklist test FAILED — webhook URL validation not enforced"
fi

# Gate 5: JWS allowlist — reject alg:none
if mvn -pl verifier-core test -Dtest=JwsAlgorithmAllowlistTest -q 2>/dev/null; then
  gate_pass "JwsAlgorithmAllowlistTest passes (alg:none rejected)"
else
  gate_fail "JwsAlgorithmAllowlistTest FAILED — alg:none may be accepted"
fi

# Gate 6: ARF conformance test suite (smoke: VC-01 to VC-04)
# VC-01: valid PID SD-JWT, VC-02: valid mDL mDoc, VC-03: expired cred, VC-04: untrusted issuer
# Full VC-01..VC-10 suite required for Phase Gate 2
if mvn -pl api-gateway test -Dtest=ArfConformanceSmokeTest -q 2>/dev/null; then
  gate_pass "ARF conformance smoke test passes (VC-01..VC-04)"
else
  gate_fail "ARF conformance smoke FAILED (VC-01..VC-04)"
fi

# Summary
log "=== Results: $PASS passed, $FAIL failed ==="
if [ "$FAIL" -gt 0 ]; then
  log "GATE STATUS: BLOCKED — resolve $FAIL failure(s) before proceeding to next phase"
  exit 1
else
  log "GATE STATUS: CLEARED — all Phase 1 criteria met"
  exit 0
fi
```

**Agent SDK upgrade path (Phase 2):** Replace `scripts/supervisor-v1.sh` with a Python
agent using `anthropic.Anthropic().beta.messages` streaming. The bash gates become
`tool_use` calls. Migration is additive — v1 script remains as a CI fallback.

---

## What Already Exists

| Sub-problem | Existing resource |
|---|---|
| OpenID4VP protocol reference | `eudi-srv-verifier-endpoint` (Kotlin — **read-only reference**, not forked) |
| JWT/JWS/JWE signing (Java) | `nimbus-jose-jwt` Maven library |
| SD-JWT Java parsing | `sd-jwt` community Java library (evaluate during Architect phase) |
| mDoc/CBOR parsing (Java) | `cbor-java` + ISO 18013-5 spec (Core Verifier Dev implements) |
| Demo issuer for testing | `issuer.eudiw.dev` |
| Reference wallet apps | `eudi-app-android-wallet-ui` + `eudi-app-ios-wallet-ui` |
| ARF spec | `eudi-doc-architecture-and-reference-framework` (GitHub) |
| Conformance test suite | EUDI Conformance Test Suite (Commission) |
| Skill infrastructure | gstack + superpowers skill ecosystem (this project) |

---

## NOT In Scope (Phase 1)

- Wallet Provider implementation (State-mandated, not our role)
- PID Issuer (public administration only)
- Proximity/BLE/NFC flows (ISO 18013-5 § proximity — Phase 3)
- Trusted Lists registration (Phase 3)
- Multi-region K8s (Phase 3)
- Mobile SDK for clients (post-Phase 3)
- Any Kotlin code (stack constraint — Java 21 only)
- Any Gradle build files (stack constraint — Maven only)
- Open source release or public repository

---

## Error & Risk Registry

| Risk | Severity | Owner Agent | Mitigation |
|---|---|---|---|
| ARF spec changes mid-build | High | BA + Architect | Weekly ARF watch, Supervisor triggers re-arch if breaking |
| **Java OpenID4VP port correctness** | **Critical** | **Core Verifier Dev + ARF Conformance Tester** | **Cross-check every protocol step against Kotlin reference. Conformance suite must pass before Phase Gate 1.** |
| No SD-JWT Java library (mature) | **Resolved** | Architect | **LOCKED: nimbus-jose-jwt 9.40** (Apache 2.0). SD-JWT disclosure verification built on top. danielfett/sd-jwt-java rejected (GPL-3.0). |
| mDoc CBOR parsing complexity | Medium | Core Verifier Dev | Implement against ISO 18013-5 spec + validate with reference wallet |
| Signing key misconfig in prod | Critical | Security Analyst | Key rotation runbook, Supervisor gate on cert validity |
| Wallet interop gaps | Medium | ARF Conformance Tester | Test against all 3 reference wallets before gate |
| Multi-tenant data leak | Critical | Security Pen Tester | Tenant isolation tests required for every API change |
| OpenID4VP spec evolution | Medium | BA + Security Analyst | Monitor OpenID Foundation drafts |
| IP/license exposure | Low | Delivery Manager | All repos private from day 1, no public packages, proprietary license header on all files |

---

## Test Plan

### Test Stack (Java 21 + Maven)

| Layer | Tool | Module | What it tests |
|---|---|---|---|
| Unit | JUnit 5 + Mockito 5 | `verifier-core`, `api-gateway` | Protocol logic, handler dispatch, claim extraction |
| Integration | Testcontainers (Postgres + Redis) | `api-gateway` | DB migrations, RLS isolation, rate limiting, webhook delivery |
| Protocol | Custom JUnit 5 extension: VP token harness | `verifier-core` | OpenID4VP flows, SD-JWT parsing, mDoc CBOR decoding, JWS allowlist |
| E2E | REST-assured + `issuer.eudiw.dev` | `api-gateway` | Full verification flow against live demo issuer |
| Security | OWASP Top 10 scan + custom JUnit tests | `api-gateway` | SSRF blocklist, nonce replay, alg:none rejection, tenant isolation |
| Conformance | EUDI Conformance Test Suite (Commission) | `api-gateway` | All required ARF test vectors — required before Phase Gate 1 |
| Load | k6 | `api-gateway` | 100 concurrent flows, p95 < 2s, throughput > 50 req/s |
| E2E wallet | Android + iOS reference wallet | Manual | QR scan → webhook delivery on real device |

**Coverage gate:** `jacoco-maven-plugin` configured in `verifier-core/pom.xml` with
`<haltOnFailure>true</haltOnFailure>` and `<minimum>0.80</minimum>`. Build fails if
line coverage drops below 80% on the `verifier-core` module. No gate on `api-gateway`
(Spring wiring code inflates denominator) — integration tests cover it instead.

**Test structure (per module):**
```
verifier-core/src/test/java/
  └── eu/eudi/verifier/
      ├── protocol/          ← OpenID4VP protocol unit tests
      │   ├── SdJwtVpHandlerTest.java
      │   ├── MdocVpHandlerTest.java
      │   └── JwsAlgorithmAllowlistTest.java
      ├── claims/            ← Claim extraction + disclosed_claims shape
      │   └── DisclosedClaimsSerializerTest.java
      └── trustedlist/       ← TrustedListService Caffeine cache
          └── TrustedListCacheTest.java

api-gateway/src/test/java/
  └── eu/eudi/gateway/
      ├── TenantIsolationTest.java      ← Testcontainers Postgres + RLS
      ├── WebhookSsrfBlocklistTest.java ← RFC1918 + loopback blocked
      ├── RateLimitingTest.java         ← Bucket4j Redis integration
      ├── NonceReplayTest.java          ← Nonce consumed → second attempt rejected
      └── ArfConformanceSmokeTest.java  ← Required test vectors
```

---

## Certifications & Authorizations

### Category 1 — Mandatory (Legal Requirement)

**RGPD / GDPR Compliance**
Not a certification — a legal obligation. Must be in place before any client sends us user data.
- DPA template (Article 28), privacy policy, sub-processor list, data retention policy
- Timeline: 2–3 weeks with a lawyer · Cost: €2–5k legal fees

**EUDI ARF Conformance**
Not a certification — passing the EU Commission's official conformance test suite. Without it wallets may refuse to interact with our verifier.
- Run EUDI Conformance Test Suite against the verifier core
- Timeline: 2–4 weeks once verifier core is built (requires real wallet devices)
- Cost: Free (Commission provides the suite) — labor only

**DORA Compliance Documentation**
Banks audit us themselves. Required for any financial sector client.
- ICT risk management policy, incident response plan, resilience test results, SLA guarantees
- Timeline: 4–6 weeks to write, ongoing maintenance · Cost: €3–8k

---

### Category 2 — Commercial Gate (Banks Won't Sign Without These)

**ISO 27001** ← Start Day 1 — 9–12 month blocker

| Phase | What | Duration |
|---|---|---|
| Gap analysis | Assess state vs. ISO 27001 controls | 3–4 weeks |
| Implement controls | Policies, access mgmt, incident response, asset inventory | 2–4 months |
| Evidence collection | System runs under documented controls — hard minimum | 3 months |
| Internal audit | Pre-certification dry run | 2–3 weeks |
| External audit Stage 1 | Auditor reviews documentation | 1–2 weeks |
| External audit Stage 2 | Auditor tests implementation on-site | 1–2 weeks |
| **Total** | | **9–12 months** |

Cost: €15–30k. Annual surveillance: €5–8k/year.

**PASSI Pentest** ← Before any bank signs
ANSSI-qualified pentest. Banks request the report during procurement.
- Firms: Wavestone, Synacktiv, Intrinsec
- Timeline: 3–6 weeks scheduling + 2 weeks test + 2 weeks report = **6–10 weeks total**
- Cost: €15–25k. Annual renewal.

**SOC 2 Type I** ← Stepping stone for international banks
- Timeline: 3–6 months · Cost: €20–40k

**SOC 2 Type II** ← Large banks and US-linked clients
- 12-month observation period — cannot be shortened
- Timeline: 14–18 months from start · Cost: €30–60k
- Start the observation clock as early as possible

---

### Category 3 — Government & Sovereign Tier

**SecNumCloud (via OVHcloud hosting)**
We don't certify our own infrastructure — we host on OVHcloud HPC which is already SecNumCloud-qualified. We inherit their qualification.
- Time: Days (infra choice) + 2–4 weeks shared responsibility documentation
- Cost: 30–40% infra premium. No certification fees.

**ANSSI Trusted Lists Registration**
To be listed as a recognized Verifier on France's TSL. Required for government clients and legally-recognized high-stakes verifications.
- Prerequisites: ISO 27001 + EUDI conformance complete
- Timeline: 6–12 months after prerequisites · Cost: €5–10k

---

### Category 4 — Competitive Advantage (Phase 3)

| Certification | What | Timeline | Cost |
|---|---|---|---|
| ISO 14001 | Environmental management — public procurement green scoring | 9–12 months | €10–20k |
| INR Numérique Responsable | French responsible digital label | 3–6 months | €5–10k |
| ISO 9001 | Quality management — some public tenders require it | 6–9 months | €10–15k |
| HDS | Health data hosting — only if targeting health sector | 12–18 months | €30–50k |

---

### Master Certification Timeline

```
Month 1     ISO 27001 gap analysis starts
            RGPD DPA + policies written
            PASSI firm scheduled
            EUDI conformance testing begins (parallel with MVP build)

Month 2–4   ISO 27001 controls implemented and running
            PASSI pentest executes → report ready (month 3)
            DORA package written

Month 3–6   ISO 27001 evidence collection (3 months hard minimum)
            SOC 2 Type I audit starts
            First beta clients possible with PASSI report + DORA docs

Month 9–12  ISO 27001 certified → first enterprise bank contracts unlocked
            SOC 2 Type I complete
            SOC 2 Type II observation period starts

Month 12–18 ANSSI Trusted Lists registration
            SOC 2 Type II complete
            SecNumCloud sovereign tier live (OVHcloud)

Month 18–24 ISO 14001 / INR for government green procurement
            Full compliance stack — no deal blocked by a missing certification
```

**The rule:** ISO 27001 takes 9–12 months regardless of how fast the code ships.
With max Claude Code the engineering is done in 6–8 weeks. Start both on the same day.

---

## Monetization Strategy

### Positioning vs. Existing KYC Providers

| Provider | Price/verification | Tech | Limitation |
|---|---|---|---|
| Onfido | €3–15 | Document capture + liveness | No wallet support, stores biometrics |
| Jumio | €2–10 | Document + face match | No eIDAS 2.0, RGPD risk |
| Stripe Identity | ~€1.50 | Document OCR | Not ARF-compliant |
| FranceConnect | Free | French SSO | France only, no API simplicity, no wallet |
| **Us** | **€0.20–0.80** | **EUDI Wallet / OpenID4VP** | **None — this is the next generation** |

We are cheaper, faster, privacy-by-design, and the only eIDAS 2.0-native option.

---

### Pricing Model — Platform Fee + Consumption

A fixed monthly platform fee (covers compliance docs, support, SLA) plus a per-verification consumption charge. Volume discounts at scale.

| Tier | Target | Platform fee | Per verification | Included verifications | Hosting |
|---|---|---|---|---|---|
> ⚠️ **Authoritative pricing source:** The Business Operations section below is the single source of truth for pricing. The table below is for positioning context only.

| Tier | Target | Platform fee | Per verification | Included verifications | Hosting |
|---|---|---|---|---|---|
| **Starter** | Fintechs, startups | €149/mo | €0.20 | 1,000/mo | Standard (AWS Paris) |
| **Growth** | Mid-size banks, insurance | €499/mo | €0.10 | 10,000/mo | Standard |
| **Scale** | Large banks, telecoms | €1,499/mo | €0.05 | 100,000/mo | Standard |
| **Sovereign** | Govt agencies, CAC40 banks | Custom | Custom | Custom | SecNumCloud |

Overages billed at the tier's per-verification rate. Annual commitment = 15% discount.

### Additional Revenue Streams

| Stream | What | Target | Pricing |
|---|---|---|---|
| **Compliance package** | DORA evidence pack, LCB-FT audit trail export, pentest report access | Banks under ACPR/DORA scrutiny | +€500/mo add-on |
| **SLA upgrade** | 99.99% SLA + 15-min RTO (standard is 99.95%) | Any tier | +€800/mo |
| **White-label / OEM** | License our solution to SIs (Capgemini, Sopra, Atos) who resell to banks | System integrators | Revenue share 25% of their contract |
| **Professional services** | Integration support, custom attribute mapping, onboarding | Enterprise clients | €1,500/day |
| **Sovereign tier premium** | SecNumCloud hosting + escrow + full compliance | Govt + regulated banks | Minimum €5k/mo + consumption |

### Unit Economics

| Metric | Value |
|---|---|
| Infrastructure cost/verification | ~€0.02–0.05 (JVM + Redis + DB) |
| Compliance amortized (fixed) | ~€15k/mo spread over client base |
| Target gross margin | 75–80% |
| Break-even clients (Starter avg) | ~50 clients |
| LTV/CAC target | > 5x |

### ARR Targets by Phase

| Phase | Timeline | Clients | ARR |
|---|---|---|---|
| Phase 1 — MVP | 0–6 months | 0 paying, 2–3 beta | €0 (product-market fit) |
| Phase 2 — SaaS Core | 6–18 months | 5–10 clients | €500k |
| Phase 3 — Production | 18–36 months | 20–50 clients | €2–5M |
| Scale | 36+ months | 100+ clients | €10M+ |

### Go-to-Market — How We Reach Banks

| Channel | Why | First target |
|---|---|---|
| **Direct — fintech-first** | Faster sales cycle, lower procurement friction, proof of concept | Lydia, Qonto, Alma, Pennylane |
| **SI partnerships** | Capgemini / Sopra / Atos have existing bank relationships and procurement frameworks | One SI partner in Phase 2 |
| **ANSSI / FranceConnect ecosystem** | Visibility with government actors evaluating eIDAS 2.0 solutions | Appear in ANSSI's eIDAS 2.0 working groups |
| **European pilots** | EU Large Scale Pilots (LSPs) give certified verifiers early access and credibility | Apply to POTENTIAL pilot in Phase 3 |
| **Direct — bank innovation labs** | BNP Paribas, Société Générale, Crédit Agricole all run innovation labs with faster procurement | Warm intro via fintech networks |

### The Moat

Four layers that compound over time:

1. **Compliance stack** — ISO 27001, SOC 2, PASSI, DORA, SecNumCloud. Takes 18–24 months to build. Competitors can copy the code, not the certifications.
2. **Trusted Lists registration** — Once we're on ANSSI's list, we're the recognized Verifier. New entrants start at zero.
3. **ARF compliance-as-a-service** — We absorb every ARF update so clients don't have to. Switching cost grows with every update.
4. **Java 21 / Maven stack** — Native to French bank engineering teams. No Kotlin friction, no Gradle learning curve, direct auditability.

---

## Competitive Differentiation — Why Not Open Source?

The EU Commission's `eudi-srv-verifier-endpoint` is free. Here is what a bank actually gets if they take it vs. what they get with us:

| What open source gives | What bank still must build |
|---|---|
| OpenID4VP core (Kotlin/Gradle) | Multi-tenant isolation |
| Basic REST endpoints | API keys + authentication |
| Docker image | Webhooks + retry + HMAC signing |
| Unit tests | Admin dashboard |
| ARF compliance at current version | ARF update maintenance forever |
| — | TLS + K8s + CI/CD |
| — | Monitoring + alerting + SLOs |
| — | Security audits (PASSI) |
| — | French regulatory compliance stack |
| — | Support + SLA |

**Real cost of the open-source path:** 6-12 months engineering, €300-500k minimum, plus €100k/year maintenance.
**Our SaaS:** POST /verifications, webhook, done. Time to first verification: < 1 day.

Additionally: our stack is **Java 21 + Maven**. Every French bank's Java team can read and audit our integration. The Kotlin fork is a foreign stack for most of them.

---

## SaaS Requirements — Banks & French Government

### Data Sovereignty & Hosting

| Requirement | Why | Implementation |
|---|---|---|
| Data hosted in France | French banks + govt cannot send PII outside French territory | AWS `eu-west-3` (Paris) for Standard tier |
| SecNumCloud | ANSSI qualification required for government and regulated banks | OVHcloud Hosted Private Cloud (SecNumCloud-qualified) for Sovereign tier |
| No US Cloud Act exposure | AWS/Azure/GCP subject to US law — blocker for sovereign clients | OVHcloud or Scaleway (French companies) for Sovereign tier |
| EU GDPR Article 44 | No personal data transfer outside EU | Covered by France-hosted infra |

**Two deployment tiers:**
- **Standard** — AWS Paris (`eu-west-3`). For commercial banks.
- **Sovereign** — OVHcloud SecNumCloud. For government agencies + highly regulated banks.

### Financial Sector Regulations

| Regulation | Scope | What we must deliver |
|---|---|---|
| **DORA** (Jan 2025) | All EU financial entities | ICT risk management evidence, incident reporting < 4h, resilience testing results, contractual guarantees. Banks must audit us. |
| **LCB-FT** (French AML) | French banks — KYC for account opening, €15k+ transactions | Legally admissible KYC record: immutable audit trail + timestamp + issuer validation, exportable per ACPR request |
| **ACPR** | French banking regulator | Immutable verification log per request, exportable on demand |
| **NIS2** | Financial services (essential entities) | Security incident reporting < 24h. Defined incident response process. |
| **PSD2 / SCA** | Payment services | Our verification serves as the identity step in SCA flows |

### Security Certifications

| Certification | What | Timeline |
|---|---|---|
| **ISO 27001** | Information security management | Required before first bank client |
| **SOC 2 Type II** | Security, availability, confidentiality (12-month observation) | End of Year 1 |
| **PASSI Pentest** | ANSSI-qualified annual penetration test | Annual, from Phase 2 |
| **Trusted Lists (ANSSI)** | Registration as recognized Verifier in French Trusted List | Phase 3 |

### Environmental / Eco-friendly

| Requirement | Regulation / Driver | What we do |
|---|---|---|
| Carbon footprint reporting | CSRD (EU), Loi Grenelle II (FR) | Publish PUE, kWh/verification, Scope 1/2/3 emissions |
| Green IT label | INR (Institut du Numérique Responsable) | Apply for Numérique Responsable certification |
| Eco-designed API | Public sector procurement criteria | Minimize payload, no over-polling, efficient query patterns |
| Renewable energy infra | Bank CSR supplier requirements | OVHcloud + Scaleway both commit to renewable energy — documented in supply chain report |
| ISO 14001 | Environmental management | Phase 3 certification goal |

**Published metric:** `X gCO₂eq per verification` — differentiator vs. Onfido/Jumio who don't publish this.

### SLO Metrics (Prometheus — Monitoring Agent)

The following metrics back the SLA numbers. Monitoring agent must define these on day 1:

| Metric | Type | SLO it backs |
|--------|------|-------------|
| `verification_request_duration_seconds` | Histogram | p95 < 2s |
| `verification_success_total` | Counter | Error rate alert (< 0.1%) |
| `verification_failure_total` | Counter | Error rate alert |
| `webhook_delivery_success_total` | Counter | Delivery SLO |
| `webhook_delivery_failure_total` | Counter | Delivery failure alert |
| `trusted_list_last_sync_timestamp` | Gauge | Alert if stale > 48h |
| `audit_hmac_write_failure_total` | Counter | Critical alert — any value > 0 |
| `tenant_quota_used_ratio` | Gauge | 80% quota warning email trigger |

### Operational SLA Requirements

| Requirement | Standard (banks) | Sovereign (govt) |
|---|---|---|
| Availability | 99.95% | 99.99% |
| RTO | < 1h | < 15min |
| RPO | < 1h | < 5min |
| Latency SLA | p95 < 2s | p95 < 2s |
| Incident notification | < 4h (DORA) | < 1h |
| Audit log retention | 5 years (AML) | 10 years |
| Maintenance window | Weekends 2-6am | 2-week notice |

### Contractual / Legal

| Requirement | What it is |
|---|---|
| **DPA** (Data Processing Agreement) | RGPD Article 28 — required before any bank sends us user data |
| **SLA contract** | Financially-backed uptime guarantees |
| **Pentest results** | Banks request most recent PASSI report under NDA |
| **Sub-processor list** | Every infra provider disclosed (RGPD Article 28.3) |
| **Right to audit** | BNP/SG-tier banks will require right to audit our infrastructure |
| **Source code escrow** | Government clients require escrow in case we shut down |

### Compliance Delivery Roadmap

| Phase | What we deliver |
|---|---|
| **Phase 1** | French hosting (AWS Paris), RGPD privacy-by-design, immutable audit log, DPA template, ISO 27001 started |
| **Phase 2** | DORA compliance package, LCB-FT admissible audit trail, SOC 2 Type II observation starts, PASSI pentest, carbon footprint published |
| **Phase 3** | SecNumCloud sovereign tier (OVHcloud), SOC 2 Type II complete, ISO 27001 certified, source code escrow, ANSSI Trusted Lists registration |

---

## GSTACK REVIEW REPORT

| Review | Trigger | Why | Runs | Status | Findings |
|--------|---------|-----|------|--------|----------|
| CEO Review | `/plan-ceo-review` | Scope & strategy | 1 | ✅ CLEAR | 8 TODOs resolved: pricing reconciled, SSRF gate added, Trusted List failover, Flyway spec, sandbox isolation, SLO metrics, webhook replay, JWS allowlist |
| Codex Review | `/codex review` | Independent 2nd opinion | 0 | — | — |
| Eng Review | `/plan-eng-review` | Architecture & tests (required) | 1 | ✅ CLEAR | 8 issues resolved: Maven multi-module, Supervisor v1 skeleton, Spring Boot 3.4.x, nonce TTL cleanup, disclosed_claims schema, test stack, Trusted List Caffeine cache, Redis quota counter |
| Design Review | `/plan-design-review` | UI/UX gaps | 0 | — | — |

**VERDICT:** CEO Review CLEAR + Eng Review CLEAR. Plan is implementation-ready for Phase 1. All architecture, testing, and data model gaps resolved. Next: run Supervisor v1 gate after each agent increment.

---

## Decision Audit Trail

<!-- AUTONOMOUS DECISION LOG -->

| # | Phase | Decision | Classification | Principle | Rationale | Rejected |
|---|-------|----------|----------------|-----------|-----------|----------|
| 1 | CEO | Use Tiered agents + Supervisor (Option A) | Mechanical | P1+P5 | Only approach with phase gates and domain clarity | Option B (no gates), Option C (fully parallel) |
| 2 | CEO | Dashboard design spec deferred to Phase 2 kickoff | Taste | P3 | Plan doc doesn't need full wireframes — Dashboard Dev agent owns that | Requiring full wireframes now |
| 3 | CEO | Privacy enforcement flagged as explicit gate criterion | Mechanical | P1 | "No attributes stored" must be verified at DB schema level, not just stated | Leaving it as prose |
| 4 | CEO | ARF weekly watch assigned to BA Agent | Mechanical | P2 | ARF is actively updated; drift without monitoring causes compliance failure | Manual / ad-hoc watch |
| 5 | Design | Dashboard min viable = 5 screens (tenant list, verification log, result detail, API keys, webhook replay) | Taste | P5 | Explicit over vague — Dashboard Dev needs a target, not "admin UI". Webhook replay added after CEO review. | Full design spec at plan stage |
| 6 | Eng | Tenant isolation added as explicit Phase Gate 1 criterion | Mechanical | P1 | Multi-tenant SaaS — isolation failure is a critical security bug | Implicit assumption |
| 7 | Eng | Webhook dispatcher scope: retry (3x), HMAC-SHA256, idempotency key | Mechanical | P1 | Missing these causes silent data loss and security issues for clients | Basic fire-and-forget webhook |
| 8 | Eng | Privacy DB constraint: store result only, never raw VP token | Mechanical | P1+P4 | RGPD + brief's privacy-by-design promise — non-negotiable | Storing full VP for debugging |
| 9 | Eng | Supervisor v1 = bash gate checker, v2 = Agent SDK app (Phase 2) | Taste | P3+P5 | Reduces implementation risk; pragmatic evolution path | Full Agent SDK from day 1 |
| 10 | Eng | Maven 4-module reactor: verifier-core / api-gateway / dashboard / infra | Mechanical | P1+P5 | Clear separation of protocol logic from Spring Boot wiring; verifier-core is testable with plain JUnit 5 | Monolithic single-module Maven project |
| 11 | Eng | Spring Boot version pinned to 3.4.x in parent BOM | Mechanical | P1 | All agents use same version; avoid split-brain dependency resolution | Each agent chooses version independently |
| 12 | Eng | VpTokenHandler<T> dispatch pattern — one handler per credential format | Mechanical | P1+P5 | Adds mDoc/DCQL without touching SD-JWT handler; each handler independently testable | Giant if-else in single handler class |
| 13 | Eng | API key format deferred to API Gateway Dev | Taste | P3 | Format is implementation detail; not a planning risk | Specifying format now and over-constraining the dev |
| 14 | Eng | Nonce cleanup: pg_cron every 5 min, idx_vs_expires index, 10-min grace buffer | Mechanical | P1+P4 | Without this, nonce table grows unbounded (1.2M rows/year) and UNIQUE index degrades | Manual cleanup / no cleanup |
| 15 | Eng | disclosed_claims canonical shape: {credential_type, issuer, claims{}} | Mechanical | P1+P5 | Bank engineers build KYC logic against this shape; must be an API contract, not an impl detail | Undefined JSONB — let dev decide at serialization time |
| 16 | Eng | Test stack: JUnit 5 + Mockito 5 + Testcontainers, jacoco 80% gate on verifier-core | Mechanical | P1+P5 | Prevents each agent picking different frameworks; 80% gate enforced in CI | Each module chooses test framework independently |
| 17 | Eng | Trusted List: Caffeine LoadingCache (1000 entries, 72h TTL), refresh every 24h, fail-open | Mechanical | P1+P4 | No HTTP on hot path; stale cache preferable to blocking verifications during ANSSI outage | Live HTTP call per verification, or Redis shared cache |
| 18 | Eng | Quota: Redis INCR (quota:{tenant_id}:{YYYY}:{MM}), synced to Postgres every 5 min | Mechanical | P1+P4 | Atomic counter avoids row-level locking at 100 req/s; eventual consistency acceptable for billing | Pessimistic SELECT FOR UPDATE per verification |

---

## Product Design

### User Stories — Core Flows

| # | As a… | I want to… | So that… | Priority |
|---|-------|-----------|----------|----------|
| US-01 | Bank integration engineer | Call POST /v1/verifications and receive a QR code | My app can display the QR to the user for wallet scanning | P0 |
| US-02 | Bank integration engineer | Receive a webhook when verification completes | My backend is notified without polling | P0 |
| US-03 | Bank integration engineer | Specify which attributes to request (name, DOB, address) | I only get the data I need — RGPD minimisation | P0 |
| US-04 | Bank integration engineer | Receive a structured JSON result with `verified: true/false` | My downstream KYC logic has a clear signal | P0 |
| US-05 | Bank compliance officer | Export the full audit trail for a given verification ID | I can respond to an ACPR inspection request | P0 |
| US-06 | Fintech product manager | See real-time verification stats in the dashboard | I can monitor adoption and funnel drop-off | P1 |
| US-07 | Tenant admin | Create and rotate API keys without contacting support | I can manage credentials autonomously | P1 |
| US-08 | Tenant admin | Set webhook endpoints and test delivery | I can validate my webhook integration before go-live | P1 |
| US-09 | Bank CISO | Download the last PASSI pentest report | I can fulfil my internal security vendor review | P1 |
| US-10 | New developer | Reach "first successful verification" in < 1 day | I can evaluate the product without a sales call | P2 |

### Onboarding Flow

```
Sign-up → Email verify → Tenant provisioned → API key issued
    → Webhook endpoint configured → Test verification (sandbox)
    → Reviewed by sales (enterprise) OR self-serve go-live (starter)
    → First production verification
```

**Step-by-step:**

| Step | Actor | System action | Exit criterion |
|------|-------|---------------|----------------|
| 1. Sign up | Developer | Create account (email + company) | Email confirmed |
| 2. Tenant provisioned | System | Create DB tenant row, generate API key, provision sandbox | Dashboard accessible |
| 3. Configure webhook | Developer | Enter HTTPS endpoint URL, optionally test delivery | Webhook receives test ping with 200 response |
| 4. Sandbox verification | Developer | Call POST /v1/verifications, scan with reference wallet | Receive `verified: true` result via webhook |
| 5. Explore dashboard | Developer | View audit trail, result detail, latency stats | — |
| 6. Go-live review | Sales / Auto | Enterprise: review call. Starter: auto-approve | Production API key activated |
| 7. Production first call | Developer | First real wallet user scanned | Customer success ping at this milestone |

### Error UX Catalog

Every error response follows this envelope:

```json
{
  "error": {
    "code": "WALLET_CREDENTIAL_EXPIRED",
    "message": "The presented credential has expired.",
    "hint": "Ask the user to renew their EUDI wallet credential.",
    "request_id": "req_01J...",
    "docs_url": "https://docs.eudi-verifier.eu/errors/WALLET_CREDENTIAL_EXPIRED"
  }
}
```

| Error code | HTTP | Cause | Client hint |
|-----------|------|-------|-------------|
| `CREDENTIAL_EXPIRED` | 422 | Credential validity period elapsed | Ask user to renew credential in wallet |
| `CREDENTIAL_REVOKED` | 422 | Issuer has revoked the credential | Cannot proceed — notify user |
| `ISSUER_NOT_TRUSTED` | 422 | Issuer not on EU Trusted List | Reject — flag for compliance review |
| `WALLET_NOT_CERTIFIED` | 422 | Wallet app not on certified wallet list | Reject — unsupported wallet |
| `PRESENTATION_EXPIRED` | 422 | VP token nonce/`iat` outside 5-minute window | Replay attack or clock skew — retry |
| `NONCE_REPLAY` | 422 | Nonce already consumed | Replay detected — log and alert |
| `SIGNATURE_INVALID` | 422 | JWS/CBOR MAC verification failed | Tampered credential — reject + alert |
| `MISSING_ATTRIBUTES` | 422 | Requested attributes not disclosed | User chose not to share — inform them |
| `SESSION_TIMEOUT` | 408 | User did not scan QR within 5 minutes | Re-initiate verification |
| `TENANT_RATE_LIMITED` | 429 | Per-tenant request quota exceeded | Retry after `Retry-After` header |
| `TENANT_QUOTA_EXCEEDED` | 429 | Monthly verification quota exhausted | Upgrade plan or contact sales |
| `INTERNAL_ERROR` | 500 | Unexpected server error | Retry with exponential backoff; contact support if persistent |

### API Versioning Strategy

**URL-based versioning:** `/v1/`, `/v2/` — no header-based versioning (breaks curl, Postman, and most HTTP clients).

| Rule | Detail |
|------|--------|
| **Stable URL** | `/v1/` is stable for the lifetime of the major version |
| **Breaking change** → new version | Adding required fields, removing fields, changing semantics = `/v2/` |
| **Non-breaking change** → same version | Adding optional fields, new endpoints, new error codes |
| **Deprecation notice** | `Sunset` response header + `Deprecation` header on deprecated endpoints |
| **Deprecation period** | Minimum 6 months from `Sunset` date before endpoint removed |
| **Sunset email** | All tenant admin emails notified at Sunset header issuance |
| **Changelog** | Public changelog at `/changelog` — every change logged |
| **Version support window** | Each major version supported for minimum 18 months after successor GA |

Example headers on a deprecated endpoint:
```
Deprecation: true
Sunset: Sat, 01 Nov 2026 00:00:00 GMT
Link: <https://docs.eudi-verifier.eu/migration/v2>; rel="successor-version"
```

---

## Technical Deep Dive

### Maven Multi-Module Structure

The project is a single Maven reactor with 4 modules. All modules share the same
`parent/pom.xml` for dependency management and plugin versions.

```
eudi-verifier/                          ← reactor root (pom.xml, packaging=pom)
├── pom.xml                             ← parent POM: Spring Boot 3.4.x BOM, Java 21, jacoco gate
├── verifier-core/                      ← pure Java, no Spring (protocol logic only)
│   └── pom.xml
├── api-gateway/                        ← Spring Boot app (depends on verifier-core)
│   └── pom.xml
├── dashboard/                          ← React SPA (built by frontend-maven-plugin)
│   └── pom.xml
└── infra/                              ← Docker Compose, K8s manifests, Flyway migration scripts
    └── pom.xml
```

**Spring Boot version: 3.4.x (pinned in parent BOM)**

Key parent POM constraints:
```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.4.3</version>  <!-- or latest 3.4.x at build time -->
</parent>
<properties>
    <java.version>21</java.version>
    <nimbus-jose-jwt.version>9.40</nimbus-jose-jwt.version>
    <bucket4j.version>8.10.1</bucket4j.version>
    <testcontainers.version>1.19.x</testcontainers.version>
</properties>
```

**Protocol handler strategy (verifier-core module):**

| Credential format | Handler class | Input | Output |
|---|---|---|---|
| SD-JWT VC | `SdJwtVpHandler.java` | Compact serialisation string | `VerificationResult` |
| mDoc (ISO 18013-5) | `MdocVpHandler.java` | CBOR-encoded DeviceResponse | `VerificationResult` |
| DCQL query | `DcqlQueryEvaluator.java` | DCQL JSON + VP token | `DisclosedClaims` |

Each handler implements `VpTokenHandler<T>` — the `api-gateway` module dispatches
based on `credential_type` header / presentation definition format. This keeps
Spring Boot dependencies out of `verifier-core` and makes each handler independently
unit-testable with plain JUnit 5 (no Spring context required).

**Flyway migrations:** `infra/src/main/resources/db/migration/` — always prefixed
`V{n}__{description}.sql`. Run automatically at `api-gateway` startup via
`spring.flyway.locations=classpath:db/migration`.

### Database Schema

All tables use PostgreSQL with Row-Level Security (RLS) for multi-tenancy.

```sql
-- Tenant registry
CREATE TABLE tenants (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug            VARCHAR(63) UNIQUE NOT NULL,         -- used in logs, never in URLs
    name            VARCHAR(255) NOT NULL,
    plan            VARCHAR(32) NOT NULL DEFAULT 'starter',
    environment     VARCHAR(16) NOT NULL DEFAULT 'PRODUCTION', -- SANDBOX | PRODUCTION
    monthly_quota   INTEGER NOT NULL DEFAULT 1000,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    suspended_at    TIMESTAMPTZ
);
-- SANDBOX tenants: excluded from billing counters and ACPR audit log export

-- API keys (hashed — never store plaintext)
CREATE TABLE api_keys (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    key_hash        CHAR(64) NOT NULL UNIQUE,            -- SHA-256 hex of raw key
    key_prefix      VARCHAR(8) NOT NULL,                 -- first 8 chars for UI display
    label           VARCHAR(128),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_used_at    TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ
);

-- Verification sessions (request lifecycle)
CREATE TABLE verification_sessions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    nonce           CHAR(43) NOT NULL UNIQUE,            -- base64url(32 random bytes)
    state           VARCHAR(32) NOT NULL DEFAULT 'pending',  -- pending|completed|expired|failed
    request_uri     TEXT NOT NULL,                       -- OpenID4VP request_uri
    presentation_definition JSONB NOT NULL,              -- what attributes were requested
    expires_at      TIMESTAMPTZ NOT NULL,                -- now() + 5 minutes (VP session timeout)
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at    TIMESTAMPTZ
);
-- Index for cleanup job — without this, DELETE WHERE expires_at < now() does a full table scan
CREATE INDEX idx_vs_expires ON verification_sessions(expires_at);
-- Cleanup: pg_cron job runs every 5 minutes, removes sessions older than 15 minutes
-- (10-min buffer after the 5-min VP session timeout to allow in-flight completions)
-- Prerequisite: CREATE EXTENSION IF NOT EXISTS pg_cron;
SELECT cron.schedule(
    'cleanup-expired-sessions',
    '*/5 * * * *',
    $$DELETE FROM verification_sessions
      WHERE expires_at < now() - interval '10 minutes'
        AND state IN ('expired', 'failed')$$
);
-- At 100k verifications/month this removes ~1.2M rows/year continuously.
-- Without this job, the table grows unbounded and nonce UNIQUE index degrades.

-- Verification results (privacy-first: never raw VP)
CREATE TABLE verification_results (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id      UUID NOT NULL REFERENCES verification_sessions(id),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    verified        BOOLEAN NOT NULL,
    failure_reason  VARCHAR(64),                         -- error code if verified=false
    disclosed_claims JSONB,                              -- ONLY requested+disclosed attributes
    issuer_did      TEXT,                                -- credential issuer identifier
    credential_type VARCHAR(128),                        -- e.g. eu.europa.ec.eudi.pid.1
    issued_at       TIMESTAMPTZ,
    expires_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
    -- CONSTRAINT: raw VP token is NEVER stored (RGPD privacy-by-design)
);
```

**`disclosed_claims` canonical JSON shape:**

The `disclosed_claims` column stores only the attributes explicitly requested by the
tenant's `presentation_definition`. Bank engineers building KYC logic must rely on
this shape — it is part of the API contract and must not change between versions.

```json
{
  "credential_type": "eu.europa.ec.eudi.pid.1",
  "issuer": "did:web:issuer.example.eu",
  "claims": {
    "family_name": "Dupont",
    "given_name": "Jean",
    "birth_date": "1985-03-22",
    "age_over_18": true,
    "nationality": "FR",
    "resident_address": "12 rue de Rivoli, 75001 Paris"
  }
}
```

For **mDoc (ISO 18013-5)** credentials the shape is identical — claims are extracted
from the CBOR `DeviceSignedItems` and mapped to the same flat `claims` object. The
`credential_type` will be `org.iso.18013.5.1.mDL` for a mobile driving licence.

Rules:
- `credential_type` uses the official namespace from ARF PID rulebook / ISO 18013-5
- `claims` contains ONLY the attributes that were both requested AND disclosed by the wallet holder
- Attributes NOT in the `presentation_definition` are never present (RGPD minimisation)
- `null` values are excluded — if a claim was requested but not disclosed, it is absent
- Date format: ISO 8601 (`YYYY-MM-DD`) for all date claims
- Boolean claims (`age_over_18`, `age_over_21`) are JSON booleans, not strings

```sql
-- Immutable audit log (append-only, tamper-evident)
CREATE TABLE audit_log (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    session_id      UUID REFERENCES verification_sessions(id),
    event_type      VARCHAR(64) NOT NULL,                -- VERIFICATION_INITIATED, COMPLETED, etc.
    actor           VARCHAR(128),                        -- API key prefix or system
    ip_address      INET,
    payload_hash    CHAR(64),                            -- SHA-256 of event payload
    hmac_sig        CHAR(64) NOT NULL,                   -- HMAC-SHA256(row_data, audit_key)
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Audit log is append-only: no UPDATE/DELETE permissions granted to app user

-- Webhook delivery tracking
CREATE TABLE webhook_deliveries (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    session_id      UUID NOT NULL REFERENCES verification_sessions(id),
    endpoint_url    TEXT NOT NULL,
    payload_hash    CHAR(64) NOT NULL,                   -- SHA-256 of JSON payload
    attempt_number  SMALLINT NOT NULL DEFAULT 1,
    http_status     SMALLINT,
    response_body   TEXT,                                -- truncated to 1KB
    delivered_at    TIMESTAMPTZ,
    next_retry_at   TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

**RLS policy (per-tenant isolation):**
```sql
ALTER TABLE verification_sessions ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON verification_sessions
    USING (tenant_id = current_setting('app.current_tenant_id')::UUID);
-- Same policy applied to all tenant-scoped tables
```

### Multi-Tenancy Model

| Concern | Approach | Rationale |
|---------|----------|-----------|
| **Data isolation** | PostgreSQL RLS — every query filtered by `tenant_id` | No cross-tenant data leak possible at DB level |
| **Connection pooling** | PgBouncer in transaction mode — `SET LOCAL app.current_tenant_id` per connection | RLS context set per-request, not per-connection |
| **API key resolution** | SHA-256 hash lookup → tenant_id loaded into request context | Key never stored plaintext; hash comparison is constant-time |
| **Tenant provisioning** | Synchronous on sign-up — row inserted, RLS policy auto-applies | No manual DB partitioning needed |
| **Noisy neighbour** | Per-tenant rate limiting (Redis) + monthly quota (Postgres counter) | One tenant cannot saturate shared infrastructure |
| **Audit trail** | All audit_log rows tagged with tenant_id | ACPR can request export filtered to one tenant |

### Secrets Management

| Environment | Signing Keys | API Master Secret | DB Password |
|-------------|-------------|-------------------|-------------|
| **Local dev** | JKS file (mkcert EC secp256r1) | `.env` file (gitignored) | Docker Postgres, `.env` |
| **CI/CD** | GitHub Actions secret | GitHub Actions secret | GitHub Actions secret |
| **Staging** | AWS Secrets Manager | AWS Secrets Manager | AWS RDS auto-rotation |
| **Production (Standard)** | AWS KMS (HSM-backed, `eu-west-3`) | AWS Secrets Manager | AWS RDS + Secrets Manager auto-rotation |
| **Production (Sovereign)** | OVHcloud KMS (SecNumCloud zone) | OVHcloud Vault | OVHcloud managed Postgres |

**Key rotation policy:**
- Signing keys: rotated every 90 days, old key kept 30 days for in-flight verifications
- API master secret: rotated every 180 days
- All rotations automated — no manual key copy-paste

### Rate Limiting

Implementation: **Bucket4j** (Java, Redis-backed token bucket) applied at Spring Security filter level.

| Limit type | Scope | Default | Override |
|-----------|-------|---------|----------|
| Per-tenant per-second | API key | 10 req/s | Per-plan config in `tenants` table |
| Per-tenant per-minute | API key | 100 req/min | Per-plan config |
| Per-tenant per-month | Verification count | See pricing tier | Configurable per contract |
| Per-IP unauthenticated | Auth endpoint | 5 req/min | Not configurable |

Response on limit exceeded:
```
HTTP 429 Too Many Requests
Retry-After: 42
X-RateLimit-Limit: 10
X-RateLimit-Remaining: 0
X-RateLimit-Reset: 1712345678
```

**Monthly quota enforcement:**

Redis INCR is the source of truth for real-time quota. PostgreSQL is the persistent record.

```
Key pattern: quota:{tenant_id}:{YYYY}:{MM}
INCR on each verification (atomic, < 1ms, no row lock)
Key expires: first day of next month (set TTL at key creation)
Sync: background @Scheduled job every 5 min:
  UPDATE tenants SET quota_used = (Redis GET key) WHERE id = {tenant_id}
```

- At 80% quota: `tenant_quota_used_ratio` Prometheus gauge triggers email warning
- At 100% quota: `TENANT_QUOTA_EXCEEDED` (HTTP 402), no new verifications until reset or upgrade
- Month rollover: Redis key expires naturally; quota_used reset to 0 in Postgres by sync job

### Trusted List Caching

The EU Trusted List (ANSSI XML feed) is cached in-process using Caffeine. Every
verification validates the credential issuer DID against this cache — it must never
be a blocking HTTP call on the hot path.

```java
// TrustedListService.java (verifier-core module)
@Service
public class TrustedListService {

    // Caffeine cache: max 1000 issuers, TTL 72h from load
    // On cache miss: return null (issuer not trusted) — do NOT make a live HTTP call
    private final LoadingCache<String, TrustedIssuer> cache;

    // Refreshed every 24h by Spring @Scheduled job
    // If refresh fails: keep stale entries (fail-open for in-flight verifications)
    //                   + fire PagerDuty alert via webhook
    //                   + log to Prometheus: trusted_list_last_sync_timestamp gauge
    @Scheduled(fixedDelay = 24 * 60 * 60 * 1000)  // 24h
    public void refreshTrustedList() { ... }

    public boolean isTrustedIssuer(String issuerDid) {
        return cache.getIfPresent(issuerDid) != null;
    }
}
```

| Parameter | Value | Rationale |
|---|---|---|
| Cache size | 1,000 issuers | Covers all current + near-future EU member state PID issuers |
| Caffeine TTL | 72h | Stale list served for up to 72h if ANSSI endpoint is down |
| Refresh schedule | Every 24h | ANSSI publishes weekly, 24h is sufficient freshness |
| Fail-open policy | Keep stale, alert | A momentary ANSSI outage must not block live verifications |
| Alert threshold | > 48h since last sync | PagerDuty fires if `trusted_list_last_sync_timestamp` is stale |

**Phase 1 gate criterion:** `TrustedListCacheTest.java` must verify that:
1. An issuer in the cache returns `isTrustedIssuer = true`
2. An unknown issuer returns `false` (no live HTTP call attempted)
3. After a simulated refresh failure, stale entries are still served

### Logging Strategy

**Rule: never log PII or cryptographic material.**

| What to log | What NEVER to log |
|-------------|-------------------|
| `session_id`, `tenant_id`, `event_type` | Raw VP token |
| `verified: true/false`, `failure_reason` | Disclosed credential attributes |
| `request_id`, `duration_ms`, `http_status` | Full `disclosed_claims` payload |
| `issuer_did`, `credential_type` | Private keys, API key raw values |
| `ip_address` (hashed in prod logs) | Nonce (after consumption) |

**Log format (structured JSON, shipped to ELK/Loki):**
```json
{
  "timestamp": "2026-04-03T14:23:01.123Z",
  "level": "INFO",
  "service": "api-gateway",
  "request_id": "req_01J8...",
  "tenant_id": "t_abc123",
  "event": "VERIFICATION_COMPLETED",
  "verified": true,
  "credential_type": "eu.europa.ec.eudi.pid.1",
  "duration_ms": 1240,
  "trace_id": "4bf92f3577b34da6"
}
```

**Log retention:** 90 days hot (ELK), 2 years cold (S3/OVHcloud Object Storage), 5 years archive (encrypted, for AML).

### Backup & Disaster Recovery

| Tier | RPO | RTO | Mechanism |
|------|-----|-----|-----------|
| Standard (AWS) | 1 hour | 1 hour | RDS automated backups (hourly snapshots), Multi-AZ standby |
| Sovereign (OVHcloud) | 5 min | 15 min | Streaming replication to secondary AZ, PITR enabled |

**DR procedure (Standard tier):**
1. Incident detected by CloudWatch / PagerDuty alert (< 2 min)
2. Runbook triggered: confirm primary failure, initiate RDS failover (automated, ~60s)
3. ECS service health check resumes on standby (< 5 min)
4. Post-incident: snapshot restored to new primary, old primary promoted to replica
5. DORA 4h notification sent if financial entity client is affected

**Backup validation:** Monthly automated restore drill — restore latest snapshot to isolated VPC, run smoke test suite, confirm row count matches. Results logged to `backup_validation_log`.

### Webhook Security

Every webhook delivery is signed and replay-protected.

**Signature:**
```
X-EUDI-Signature: t=1712345678,v1=hmac_sha256_hex
```
- `t` = Unix timestamp of delivery attempt
- `v1` = `HMAC-SHA256(webhook_secret, t + "." + json_body)`

**Client verification (Java example):**
```java
String expectedSig = HMAC.sha256(webhookSecret, timestamp + "." + body);
boolean valid = MessageDigest.isEqual(
    expectedSig.getBytes(), receivedSig.getBytes()  // constant-time
);
if (!valid || Math.abs(now() - timestamp) > 300) throw new WebhookRejectedException();
```

**Replay protection:** reject any delivery where `|now - t| > 300 seconds`.

**Retry policy:**
| Attempt | Delay |
|---------|-------|
| 1 | Immediate |
| 2 | 30 seconds |
| 3 | 5 minutes |
| 4 | 30 minutes |
| 5 | 2 hours |

After 5 failures: delivery marked `FAILED`, tenant admin notified by email, event remains in `webhook_deliveries` for manual replay via dashboard.

---

## Business Operations

### Billing & Metering

**Metering pipeline:**
```
API call → Redis INCR (atomic, per-tenant) → every 5min sync to Postgres
         → monthly invoice generated via Stripe → overage charged on invoice
```

| Plan | Monthly verifications | Price | Overage |
|------|-----------------------|-------|---------|
| Starter | 1,000 | €149/mo | €0.20/verification |
| Growth | 10,000 | €499/mo | €0.10/verification |
| Scale | 100,000 | €1,499/mo | €0.05/verification |
| Enterprise | Custom | Custom | Negotiated |
| Sovereign Add-on | +€500/mo on Scale+ | OVHcloud infra included | Same rates |

**Stripe integration:**
- Usage-based billing via Stripe Billing Meter API
- Invoices generated on the 1st of each month
- Overage invoiced 5 days after month close (allows for sync lag)
- Failed payment: 3-day grace period, then API key suspended (not deleted)

**Unit economics targets:**

| Metric | Target |
|--------|--------|
| Gross margin | > 75% |
| CAC payback | < 12 months |
| LTV/CAC | > 5x |
| Cost per verification | < €0.008 at scale |

### Support Model

| Tier | SLA | Channel | Response time |
|------|-----|---------|---------------|
| Starter | Business hours | Email ticket | < 24h |
| Growth | Business hours | Email + Slack shared | < 8h |
| Scale | Extended (8am-10pm CET) | Email + Slack dedicated | < 4h |
| Enterprise | 24/7 | Dedicated Slack + phone | < 1h P0/P1, < 4h P2 |
| Sovereign | 24/7 + on-site option | Dedicated + phone | < 1h all severities |

**Escalation path:**
1. L1 — Integration support (webhook config, API key issues, sandbox questions)
2. L2 — Product engineering (ARF compliance questions, result interpretation)
3. L3 — Security / compliance (PASSI report requests, ACPR audit, DORA evidence pack)

**Status page:** public at `status.eudi-verifier.eu` — updated within 15 minutes of incident start.

### Pilot Program

How we sign first 2–3 beta clients before full certification:

| Stage | What we offer | What we ask |
|-------|---------------|-------------|
| **Alpha pilot** (0–3 months) | Free sandbox access, weekly sync, dedicated Slack | Written feedback, 1 case study |
| **Beta pilot** (3–6 months) | Free production access (capped at 500 verifications/mo), SLA on best-effort basis | NDA + reference customer status, co-authored press release at GA |
| **Early adopter** (6–12 months) | 50% discount for 12 months, named in compliance docs | Formal endorsement, ACPR evidence co-development |

**Selection criteria for pilot clients:**
- French fintech or regulated entity (bank, insurance, payment institution)
- Has a live eIDAS 2.0 use case planned for 2026–2027
- Engineering team capable of REST API integration
- Willing to participate in monthly feedback sessions

### Partnership Terms

| Partner type | Model | Revenue share | What they bring |
|-------------|-------|---------------|-----------------|
| **System Integrators** (Capgemini, Sopra, Atos) | Referral + reseller | 20% of Year 1 ARR on referred clients | Bank relationships, procurement framework navigation |
| **Wallet providers** (Thales, IN Groupe) | Technology partner | No rev share — mutual certification benefit | Joint demos, co-marketing, interop testing |
| **Cloud partners** (OVHcloud, Scaleway) | Infrastructure partner | Co-sell credits + marketplace listing | SecNumCloud path, French cloud credibility |
| **Consultancies** | Referral | 10% of Year 1 ARR | Project-level introductions |

**SI agreement terms:**
- Minimum 6-month exclusivity window per named client introduction
- SI must complete 2-day technical enablement before selling
- Deal registration required within 30 days of client introduction
- Rev share paid quarterly, 30-day net

---

## Regulatory Deep Dive

### Data Residency — Technical Enforcement

"Data hosted in France" must be a technical guarantee, not just a contractual promise.

| Layer | Standard tier (AWS `eu-west-3`) | Sovereign tier (OVHcloud SecNumCloud) |
|-------|--------------------------------|--------------------------------------|
| **Compute** | ECS tasks in `eu-west-3` only — no cross-region replication | OVHcloud Dedicated Servers, Gravelines + Roubaix DCs |
| **Database** | RDS in `eu-west-3`, Multi-AZ within same region | OVHcloud Managed PostgreSQL, FR DCs only |
| **Object storage** | S3 in `eu-west-3`, bucket policy denies replication | OVHcloud Object Storage, FR region |
| **Backups** | S3 cross-AZ within `eu-west-3` only | OVHcloud backup within FR |
| **Logs** | CloudWatch `eu-west-3`, no cross-region export | OVHcloud Logs Data Platform, FR |
| **CDN** | CloudFront with `PriceClass_100` limited to EU PoPs | None — direct only |
| **DNS** | AWS Route 53 (no PII in DNS) | OVHcloud DNS |

**Technical controls:**
- AWS SCP (Service Control Policy) at organization level: deny any API call that references a non-EU region
- OVHcloud: contractual + technical DCs restricted to FR — verified in annual audit
- KMS keys are region-bound (`eu-west-3`) — data encrypted with regional keys cannot be decrypted outside region

**Evidence for ACPR / bank audit:**
- Annual data residency attestation from hosting provider
- AWS Config rule: `EC2_INSTANCE_IN_ALLOWED_REGION` with `eu-west-3` only
- Quarterly internal audit report showing zero cross-region data transfers

### Audit Log Format (ACPR-Acceptable)

Each audit log entry exported for regulatory inspection:

```json
{
  "schema_version": "1.0",
  "entry_id": "al_01J8K2M3N4P5Q6R7",
  "tenant_id": "t_abc123",
  "tenant_name": "Banque Exemple SA",
  "session_id": "vs_01J8K2...",
  "event_type": "VERIFICATION_COMPLETED",
  "event_timestamp": "2026-04-03T14:23:01.123Z",
  "actor": "apikey:sk_live_****1234",
  "ip_address_hash": "sha256:a1b2c3...",
  "result": {
    "verified": true,
    "credential_type": "eu.europa.ec.eudi.pid.1",
    "issuer_did": "did:x509:0:sha256:...",
    "credential_issued_at": "2025-01-15T10:00:00Z",
    "credential_expires_at": "2027-01-15T10:00:00Z"
  },
  "integrity": {
    "payload_hash": "sha256:d4e5f6...",
    "hmac_sig": "sha256:7g8h9i...",
    "hmac_key_id": "audit-key-2026-q1"
  }
}
```

**Tamper-evidence:** `hmac_sig = HMAC-SHA256(audit_key, payload_hash + entry_id + event_timestamp)`. Audit key rotates quarterly, old key kept 10 years. ACPR inspector can verify any entry is unmodified.

**Export format:** NDJSON (one JSON object per line) — machine-readable, importable into ACPR's systems. Delivered as signed, encrypted ZIP via secure transfer channel.

### Incident Response — DORA Compliance

**Severity levels:**

| Level | Definition | DORA notification | Client notification | Internal response |
|-------|-----------|-------------------|--------------------|--------------------|
| **P0** | Full service outage | 4h to competent authority | 1h to affected clients | Immediate all-hands, CEO informed |
| **P1** | Partial outage (>10% errors) or data integrity concern | 4h if financial entity affected | 2h to affected clients | On-call + engineering lead paged |
| **P2** | Degraded performance (p95 > 5s) | Not required unless prolonged | Status page updated within 15min | On-call responds |
| **P3** | Minor issue, no user impact | Not required | None | Ticket created, resolved in sprint |

**DORA 4-hour notification procedure (P0/P1):**
1. T+0: PagerDuty alert fired, on-call engineer acknowledges
2. T+15min: Incident bridge opened (Slack #incident channel), severity assessed
3. T+30min: If P0/P1 confirmed — draft DORA notification prepared from template
4. T+2h: Status page updated, affected clients emailed
5. T+4h: DORA notification submitted to competent authority (ACPR for French banks)
6. T+72h: Preliminary post-mortem published internally
7. T+30 days: Final RCA + remediation plan submitted to authority

**Post-mortem template fields:** timeline, root cause, affected tenants, verification count impacted, data integrity assessment, corrective actions, preventive measures, ARF/DORA compliance impact.

### eIDAS Monitoring — Staying Current

The ARF is a living document. Missing an update can invalidate our certification.

| Source | Frequency | Owner agent | Action |
|--------|-----------|-------------|--------|
| EU Commission ARF releases (GitHub: eu-digital-identity-wallet/eudi-doc-architecture-and-reference-framework) | Weekly check | BA Agent | Diff new version vs. current, flag breaking changes |
| ETSI standards updates (TS 119 461, EN 319 411) | Monthly | Security Agent | Review, assess impact on credential validation |
| ANSSI Trusted List updates | Weekly | Compliance Agent | Pull new XML, update trusted issuer cache |
| OpenID Foundation (OpenID4VP spec) | Per release | Architect Agent | Assess spec delta, schedule implementation sprint if needed |
| EU Official Journal (eIDAS 2.0 implementing acts) | Weekly | BA Agent | Monitor for new delegated/implementing regulations |
| DORA regulatory technical standards updates | Per ESMA/EBA release | Compliance Agent | Update contractual guarantees + evidence pack |

**Re-certification triggers** (any of these = stop feature work, re-certify first):
- ARF mandatory attribute list changes
- OpenID4VP protocol version bump (draft → final or major draft revision)
- New credential format mandated by Commission
- ANSSI Trusted List schema change
- ACPR issues new guidance on digital identity audit requirements

---

## Growth & Expansion

### EU Member State Expansion

| Country | National wallet | Trusted List authority | Timeline | Notes |
|---------|----------------|----------------------|----------|-------|
| **France** | France Identité (IN Groupe) | ANSSI | Phase 1 | First market — our home |
| **Germany** | Bundesdruckerei / Authada | BSI | Phase 3 | Largest EU economy — high priority |
| **Spain** | FNMT-RCM wallet | MINECO | Phase 3 | Strong digital ID adoption |
| **Italy** | IPZS wallet | AgID | Phase 3 | Government-driven rollout |
| **Netherlands** | Digid wallet | RDI | Phase 3 | Advanced digital infrastructure |
| **Belgium** | Itsme | CCB | Scale | Strong fintech ecosystem |

**Expansion checklist per country:**
1. Register on national Trusted List (authority contact, documentation, timeline: 3–6 months)
2. Validate national wallet interop (obtain test wallet + credentials from national authority)
3. Legal review: any national implementing regulation beyond eIDAS 2.0 base
4. Update Trusted Issuer cache with national issuers
5. Localize dashboard + error messages
6. Assign a country contact (sales/support) or partner with local SI

### Cross-Border Flows

**How it works out of the box:**

OpenID4VP is protocol-agnostic to national borders. A French bank using our verifier can verify a German citizen's eIDAS 2.0 wallet credential without any configuration change, because:

1. German wallet presents credentials signed by German issuer (Bundesdruckerei)
2. Our verifier checks German issuer against **EU-level Trusted List** (all national lists federated into the European Trusted List)
3. Verification succeeds — no per-country code needed

**What we must maintain for cross-border:**
- Pull all EU national Trusted Lists (automated daily sync from Commission's central list)
- Validate issuer certificates against each national PKI
- Handle national credential schemas (each country may have slightly different PID attribute names) — normalization layer maps them to common output schema

**Cross-border use case example:**
```
French bank (client) → POST /v1/verifications (requested: family_name, given_name, birth_date)
→ German user scans QR with German eIDAS 2.0 wallet
→ German wallet presents eu.europa.ec.eudi.pid.1 credential
→ Our verifier validates against German Trusted List entry
→ Webhook: { verified: true, country: "DE", attributes: { family_name: "Müller", ... } }
```

### Attribute Marketplace — Beyond PID

The eIDAS 2.0 ecosystem goes beyond the basic PID (identity document). **Electronic Attestations of Attributes (EAA)** are sector-specific credentials.

| EAA type | Issuer type | Use case | Our role |
|----------|------------|----------|----------|
| **mDL** (mobile driving licence, ISO 18013-5) | National DMV | Age verification, car rental, KYC | Verify mDL + extract attributes |
| **Professional qualification** (lawyer, doctor, engineer) | Professional bodies | Access to regulated services | Verify credential + issuer |
| **Educational diploma** | Universities (Europass) | Employment, regulated profession access | Verify + map to ESCO skills |
| **Social security number** | National social security bodies | Benefits, tax, cross-border employment | Verify + selective disclosure |
| **Bank account ownership** (EBA pilot) | Banks | Open banking identity | Verify bank-issued EAA |
| **Health insurance card** | National health funds | Cross-border healthcare access | Verify + extract coverage data |

**Marketplace model:**
- Each EAA type is a configurable "attribute pack" in the dashboard
- Client selects which EAAs to request alongside PID
- We handle the credential format diversity (SD-JWT VC, mDoc, JSON-LD VC)
- EAA packs priced as add-on: +€X/mo per EAA type enabled

**Revenue opportunity:** EAA verification commands premium pricing vs. basic PID. A bank verifying both identity + bank account ownership in one flow pays 2x vs. PID-only.

---

## GSTACK REVIEW REPORT

| Review | Trigger | Why | Runs | Status | Findings |
|--------|---------|-----|------|--------|----------|
| CEO Review | `/plan-ceo-review` | Scope & strategy | 0 | — | — |
| Codex Review | `/codex review` | Independent 2nd opinion | 0 | — | — |
| Eng Review | `/plan-eng-review` | Architecture & tests (required) | 1 | CLEAR (PLAN) | 6 issues, 1 critical gap (\_sd\_alg deferred by user) |
| Design Review | `/plan-design-review` | UI/UX gaps | 0 | — | — |

**VERDICT:** ENG CLEARED — 6 issues resolved, 3 TODOs deferred, 1 critical gap user-accepted (\_sd\_alg).
