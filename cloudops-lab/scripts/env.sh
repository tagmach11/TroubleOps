#!/usr/bin/env bash
# Local JDK 17 + Maven for build verification (no system install required).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOOLS="$ROOT/.tools"

export JAVA_HOME="$TOOLS/jdk-17/Contents/Home"
export PATH="$JAVA_HOME/bin:$TOOLS/apache-maven-3.9.9/bin:$PATH"

if [[ ! -x "$JAVA_HOME/bin/java" ]]; then
  echo "Missing $TOOLS/jdk-17 — run: cloudops-lab/scripts/bootstrap-tools.sh"
  exit 1
fi

cd "$ROOT"
if (($#)); then
  exec "$@"
fi
