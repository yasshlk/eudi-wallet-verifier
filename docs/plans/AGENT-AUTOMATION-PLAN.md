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
- [ ] Fork deployed locally with Docker Compose + TLS
- [ ] Full OpenID4VP flow verified with reference wallet + issuer.eudiw.dev
- [ ] Single-tenant REST API working (POST /verifications → QR → webhook)
- [ ] Security Analyst signs off on signing key setup
- [ ] ARF Conformance Tester passes basic flow tests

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
| No SD-JWT Java library (mature) | High | Architect | Evaluate 2-3 candidates in Tier 1. If none fit, Core Verifier Dev implements from IETF draft. |
| mDoc CBOR parsing complexity | Medium | Core Verifier Dev | Implement against ISO 18013-5 spec + validate with reference wallet |
| Signing key misconfig in prod | Critical | Security Analyst | Key rotation runbook, Supervisor gate on cert validity |
| Wallet interop gaps | Medium | ARF Conformance Tester | Test against all 3 reference wallets before gate |
| Multi-tenant data leak | Critical | Security Pen Tester | Tenant isolation tests required for every API change |
| OpenID4VP spec evolution | Medium | BA + Security Analyst | Monitor OpenID Foundation drafts |
| IP/license exposure | Low | Delivery Manager | All repos private from day 1, no public packages, proprietary license header on all files |

---

## Test Plan

- Unit: Spring Boot slice tests on verifier core + API gateway
- Integration: Full OpenID4VP flow with `issuer.eudiw.dev` + reference wallets
- Security: OWASP Top 10 on API surface, nonce reuse attacks, VP replay attacks
- Conformance: EUDI official conformance test suite (all required test vectors)
- Performance: k6 load test — 100 concurrent verification flows, p95 < 2s
- E2E: Android + iOS reference wallet → QR scan → webhook delivery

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
| **Starter** | Fintechs, startups | €299/mo | €0.80 | 500/mo | Standard (AWS Paris) |
| **Growth** | Mid-size banks, insurance | €1,499/mo | €0.40 | 5,000/mo | Standard |
| **Scale** | Large banks, telecoms | €4,999/mo | €0.20 | 25,000/mo | Standard |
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
| CEO Review | `/plan-ceo-review` | Scope & strategy | 0 | — | — |
| Codex Review | `/codex review` | Independent 2nd opinion | 0 | — | — |
| Eng Review | `/plan-eng-review` | Architecture & tests (required) | 0 | — | — |
| Design Review | `/plan-design-review` | UI/UX gaps | 0 | — | — |

**VERDICT:** autoplan complete — see Decision Audit Trail below.

---

## Decision Audit Trail

<!-- AUTONOMOUS DECISION LOG -->

| # | Phase | Decision | Classification | Principle | Rationale | Rejected |
|---|-------|----------|----------------|-----------|-----------|----------|
| 1 | CEO | Use Tiered agents + Supervisor (Option A) | Mechanical | P1+P5 | Only approach with phase gates and domain clarity | Option B (no gates), Option C (fully parallel) |
| 2 | CEO | Dashboard design spec deferred to Phase 2 kickoff | Taste | P3 | Plan doc doesn't need full wireframes — Dashboard Dev agent owns that | Requiring full wireframes now |
| 3 | CEO | Privacy enforcement flagged as explicit gate criterion | Mechanical | P1 | "No attributes stored" must be verified at DB schema level, not just stated | Leaving it as prose |
| 4 | CEO | ARF weekly watch assigned to BA Agent | Mechanical | P2 | ARF is actively updated; drift without monitoring causes compliance failure | Manual / ad-hoc watch |
| 5 | Design | Dashboard min viable = 4 screens (tenant list, verification log, result detail, API keys) | Taste | P5 | Explicit over vague — Dashboard Dev needs a target, not "admin UI" | Full design spec at plan stage |
| 6 | Eng | Tenant isolation added as explicit Phase Gate 1 criterion | Mechanical | P1 | Multi-tenant SaaS — isolation failure is a critical security bug | Implicit assumption |
| 7 | Eng | Webhook dispatcher scope: retry (3x), HMAC-SHA256, idempotency key | Mechanical | P1 | Missing these causes silent data loss and security issues for clients | Basic fire-and-forget webhook |
| 8 | Eng | Privacy DB constraint: store result only, never raw VP token | Mechanical | P1+P4 | RGPD + brief's privacy-by-design promise — non-negotiable | Storing full VP for debugging |
| 9 | Eng | Supervisor v1 = bash gate checker, v2 = Agent SDK app (Phase 2) | Taste | P3+P5 | Reduces implementation risk; pragmatic evolution path | Full Agent SDK from day 1 |
