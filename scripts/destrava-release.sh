#!/usr/bin/env bash
set -euo pipefail

cd /workspaces/midiastory-

PROTECTED="docs/MOTOR_CRESCIMENTO_META.md"
BRANCH="fix/p0-p1-release-3.1.0"

echo "=== 1. CHECK SECRETS ==="
if rg -n "sbp_v0_" scripts/ .github/ 2>/dev/null; then
  echo "ERRO: token sbp_v0_ encontrado" >&2
  exit 1
fi
echo "SECRETS_OK=1"

echo "=== 2. SYNTAX CHECK ==="
for f in scripts/auditor-autoevolutivo.mjs scripts/conselho-trindade.mjs scripts/fabrica-autonoma-24h.mjs; do
  [ -f "$f" ] && node --check "$f"
done
echo "SYNTAX_OK=1"

echo "=== 3. DIFF STATS (EXCLUDING PROTECTED) ==="
git diff --shortstat -- . ":!${PROTECTED}" || true

echo "=== 4. BRANCH + COMMIT + PUSH ==="
git checkout -B "${BRANCH}"
git add -A -- . ":!${PROTECTED}"
git reset -q -- package-lock.json "t --workflow=android.yml --limit 5gh workflow run android.yml --ref <branch>" 2>/dev/null || true

if git diff --cached --quiet; then
  echo "NOTHING_TO_COMMIT=1"
else
  git diff --cached --stat
  git diff --cached --quiet -- "${PROTECTED}" && true
  git diff --cached --name-only
  git commit -m "fix(release): p0 secrets/abiFilters and p1 docs/aso/seo for 3.1.0"
  git push -u origin "${BRANCH}"
fi

echo "=== 5. SUMMARY ==="
echo "BRANCH=$(git branch --show-current)"
echo "HEAD=$(git rev-parse --short HEAD)"
git status --short
