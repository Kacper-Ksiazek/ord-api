#!/usr/bin/env bash
# Prints BEFORE (main / no sanitizer) vs AFTER (branch) behavior for the 2027-01-01 production audit.
# Usage: ./scripts/production-audit-evidence.sh [before|after]
set -euo pipefail
cd "$(dirname "$0")/.."

MODE="${1:-after}"
echo "=== ORD production audit evidence (${MODE}) ==="
echo

echo "--- Message analysis (stubbed contradictory LLM output) ---"
./mvnw -q -DskipTests exec:java \
  -Dexec.mainClass="com.ord.audit.ProductionAuditEvidenceKt" \
  -Dexec.classpathScope=test \
  -Dexec.args="analysis ${MODE}" 2>/dev/null || \
  ./mvnw -q -Dtest=ProductionAuditEvidenceTest -DfailIfNoTests=false test -Daudit.mode="${MODE}" 2>&1 | sed -n '/--- ANALYSIS/,/--- INTERLOCUTORS/p'

echo
echo "--- Eight sequential interlocutor avatars (accumulating recentInterlocutors) ---"
./mvnw -q -Dtest=ProductionAuditEvidenceTest#eightSequentialInterlocutors -DfailIfNoTests=false test 2>&1 | sed -n '/--- INTERLOCUTORS ---/,/^$/p' || true