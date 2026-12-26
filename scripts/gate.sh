#!/usr/bin/env bash
# Quality gate (CONTRIBUTING.md). Same command locally and in CI; commit only after it prints GATE OK.
# Docs only until the app scaffold lands; the scaffold PR adds the Gradle build, tests and lint here.
set -euo pipefail
cd "$(dirname "$0")/.."

bash scripts/check-docs.sh

echo "GATE OK"
