#!/usr/bin/env bash
# Quality gate (CONTRIBUTING.md). Same command locally and in CI; commit only after it prints GATE OK.
set -euo pipefail
cd "$(dirname "$0")/.."

./gradlew --no-daemon check assembleDebug

# The build exports the Room schema. A difference that is not staged or committed means the schema moved without
# anyone looking: print it so it shows in the CI log, then fail. Staged files pass, or no commit could add one.
untracked=$(git ls-files --others --exclude-standard -- app/schemas)
if ! git diff --quiet -- app/schemas || [ -n "$untracked" ]; then
  echo "app/schemas changed or is not committed:"
  git status --porcelain -- app/schemas
  git diff -- app/schemas
  exit 1
fi

bash scripts/check-docs.sh

echo "GATE OK"
