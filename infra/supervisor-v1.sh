#!/usr/bin/env bash
# supervisor-v1.sh — Phase Gate Enforcer v1
# Runs all 6 required checks before any release tag is created.
# Exit code 0 = ALL GATES PASS. Exit code 1 = one or more FAILED.

set -euo pipefail

PASS=0
FAIL=0
FAILURES=()

log_pass() { echo "  ✅ PASS: $1"; ((PASS++)); }
log_fail() { echo "  ❌ FAIL: $1"; ((FAIL++)); FAILURES+=("$1"); }

echo ""
echo "╔══════════════════════════════════════════════════════════╗"
echo "║  EUDI Verifier — Phase Gate Supervisor v1                ║"
echo "╚══════════════════════════════════════════════════════════╝"
echo ""

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_ROOT"

# ─── Gate 0: Maven build ──────────────────────────────────────
echo "Gate 0 — Maven build (compile + test)"
if mvn verify -pl verifier-core,api-gateway -am --no-transfer-progress -q 2>/dev/null; then
    log_pass "Maven build: verifier-core + api-gateway"
else
    log_fail "Maven build failed — check mvn verify output"
fi

# ─── Gate 1: JaCoCo 80% coverage ─────────────────────────────
echo ""
echo "Gate 1 — JaCoCo coverage ≥ 80% (verifier-core)"
JACOCO_XML="verifier-core/target/site/jacoco/jacoco.xml"
if [ -f "$JACOCO_XML" ]; then
    # Extract line coverage ratio
    COVERED=$(grep -oP 'type="LINE".*?covered="\K[0-9]+' "$JACOCO_XML" | head -1 || echo 0)
    MISSED=$(grep -oP 'type="LINE".*?missed="\K[0-9]+' "$JACOCO_XML" | head -1 || echo 1)
    TOTAL=$((COVERED + MISSED))
    if [ "$TOTAL" -gt 0 ]; then
        RATIO=$(echo "scale=2; $COVERED * 100 / $TOTAL" | bc)
        if (( $(echo "$RATIO >= 80" | bc -l) )); then
            log_pass "JaCoCo line coverage: ${RATIO}%"
        else
            log_fail "JaCoCo line coverage ${RATIO}% < 80% required"
        fi
    else
        log_fail "JaCoCo report found but no LINE counters"
    fi
else
    log_fail "JaCoCo report missing: run mvn verify first"
fi

# ─── Gate 2: TenantIsolationTest ─────────────────────────────
echo ""
echo "Gate 2 — TenantIsolationTest (multi-tenant data isolation)"
if mvn test -pl api-gateway -Dtest=TenantIsolationTest --no-transfer-progress -q 2>/dev/null; then
    log_pass "TenantIsolationTest: tenant data isolation verified"
else
    log_fail "TenantIsolationTest FAILED — cross-tenant data leak possible"
fi

# ─── Gate 3: WebhookSsrfBlocklistTest ────────────────────────
echo ""
echo "Gate 3 — WebhookSsrfBlocklistTest (SSRF prevention)"
if mvn test -pl api-gateway -Dtest=WebhookSsrfBlocklistTest --no-transfer-progress -q 2>/dev/null; then
    log_pass "WebhookSsrfBlocklistTest: RFC1918 + loopback + metadata blocked"
else
    log_fail "WebhookSsrfBlocklistTest FAILED — SSRF vulnerability present"
fi

# ─── Gate 4: JwsAlgorithmAllowlistTest ───────────────────────
echo ""
echo "Gate 4 — JwsAlgorithmAllowlistTest (ES256/ES384 only)"
if mvn test -pl verifier-core -Dtest=JwsAlgorithmAllowlistTest --no-transfer-progress -q 2>/dev/null; then
    log_pass "JwsAlgorithmAllowlistTest: alg:none and RS256 rejected"
else
    log_fail "JwsAlgorithmAllowlistTest FAILED — dangerous algorithm accepted"
fi

# ─── Gate 5: ArfConformanceSmokeTest ─────────────────────────
echo ""
echo "Gate 5 — ArfConformanceSmokeTest (SD-JWT + mDoc basic flows)"
if mvn test -pl verifier-core -Dtest=ArfConformanceSmokeTest --no-transfer-progress -q 2>/dev/null; then
    log_pass "ArfConformanceSmokeTest: SD-JWT and mDoc basic verification passes"
else
    log_fail "ArfConformanceSmokeTest FAILED — ARF conformance broken"
fi

# ─── Summary ─────────────────────────────────────────────────
echo ""
echo "══════════════════════════════════════════════════════════"
echo " Results: ${PASS} PASS  /  ${FAIL} FAIL"
echo "══════════════════════════════════════════════════════════"

if [ ${FAIL} -eq 0 ]; then
    echo ""
    echo "  ✅ ALL PHASE GATES PASS — ready to tag release"
    echo ""
    exit 0
else
    echo ""
    echo "  ❌ BLOCKED — fix the following before tagging:"
    for f in "${FAILURES[@]}"; do
        echo "    • $f"
    done
    echo ""
    exit 1
fi
