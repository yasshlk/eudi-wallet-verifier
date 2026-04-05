#!/usr/bin/env bash
# supervisor-v1.sh — Phase Gate Enforcer v1
# Runs all 6 required checks before any release tag is created.
# Exit code 0 = ALL GATES PASS. Exit code 1 = one or more FAILED.

set -euo pipefail

PASS=0
FAIL=0
FAILURES=()

log_pass() { echo "  ✅ PASS: $1"; PASS=$((PASS + 1)); }
log_fail() { echo "  ❌ FAIL: $1"; FAIL=$((FAIL + 1)); FAILURES+=("$1"); }

echo ""
echo "╔══════════════════════════════════════════════════════════╗"
echo "║  EUDI Verifier — Phase Gate Supervisor v1                ║"
echo "╚══════════════════════════════════════════════════════════╝"
echo ""

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_ROOT"

# Resolve mvn — support local install on macOS
MVN="${MVN:-$(command -v mvn 2>/dev/null || echo /opt/homebrew/bin/mvn)}"

# ─── Gate 0: Maven build ──────────────────────────────────────
echo "Gate 0 — Maven build (compile + test)"
if "$MVN" verify -pl verifier-core,api-gateway -am --no-transfer-progress -q \
    -Dlogging.level.root=OFF -Dorg.slf4j.simpleLogger.log.ROOT=off \
    >/dev/null 2>&1; then
    log_pass "Maven build: verifier-core + api-gateway"
else
    log_fail "Maven build failed — check mvn verify output"
fi

# ─── Gate 1: JaCoCo 80% coverage ─────────────────────────────
echo ""
echo "Gate 1 — JaCoCo coverage ≥ 80% (verifier-core)"
JACOCO_XML="verifier-core/target/site/jacoco/jacoco.xml"
if [ -f "$JACOCO_XML" ]; then
    # Parse report-level LINE counter with Python (portable, no grep -P dependency)
    COVERAGE_RESULT=$(python3 - "$JACOCO_XML" <<'PYEOF'
import sys, xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
for c in tree.getroot().findall('counter'):
    if c.get('type') == 'LINE':
        covered = int(c.get('covered', 0))
        missed  = int(c.get('missed', 0))
        total   = covered + missed
        ratio   = covered * 100 / total if total > 0 else 0
        print(f"{ratio:.1f}")
        sys.exit(0)
print("0")
PYEOF
    )
    if [ -n "$COVERAGE_RESULT" ] && awk "BEGIN{exit !($COVERAGE_RESULT >= 80)}"; then
        log_pass "JaCoCo line coverage: ${COVERAGE_RESULT}%"
    else
        log_fail "JaCoCo line coverage ${COVERAGE_RESULT}% < 80% required"
    fi
else
    log_fail "JaCoCo report missing: run mvn verify first"
fi

# ─── Gate 2: TenantIsolationTest ─────────────────────────────
echo ""
echo "Gate 2 — TenantIsolationTest (multi-tenant data isolation)"
if "$MVN" test -pl api-gateway -Dtest=TenantIsolationTest --no-transfer-progress -q >/dev/null 2>&1; then
    log_pass "TenantIsolationTest: tenant data isolation verified"
else
    log_fail "TenantIsolationTest FAILED — cross-tenant data leak possible"
fi

# ─── Gate 3: WebhookSsrfBlocklistTest ────────────────────────
echo ""
echo "Gate 3 — WebhookSsrfBlocklistTest (SSRF prevention)"
if "$MVN" test -pl api-gateway -Dtest=WebhookSsrfBlocklistTest --no-transfer-progress -q >/dev/null 2>&1; then
    log_pass "WebhookSsrfBlocklistTest: RFC1918 + loopback + metadata blocked"
else
    log_fail "WebhookSsrfBlocklistTest FAILED — SSRF vulnerability present"
fi

# ─── Gate 4: JwsAlgorithmAllowlistTest ───────────────────────
echo ""
echo "Gate 4 — JwsAlgorithmAllowlistTest (ES256/ES384 only)"
if "$MVN" test -pl verifier-core -Dtest=JwsAlgorithmAllowlistTest --no-transfer-progress -q >/dev/null 2>&1; then
    log_pass "JwsAlgorithmAllowlistTest: alg:none and RS256 rejected"
else
    log_fail "JwsAlgorithmAllowlistTest FAILED — dangerous algorithm accepted"
fi

# ─── Gate 5: ArfConformanceSmokeTest ─────────────────────────
echo ""
echo "Gate 5 — ArfConformanceSmokeTest (SD-JWT + mDoc basic flows)"
if "$MVN" test -pl verifier-core -Dtest=ArfConformanceSmokeTest --no-transfer-progress -q >/dev/null 2>&1; then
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
