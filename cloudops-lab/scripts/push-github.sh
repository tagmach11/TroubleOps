#!/usr/bin/env bash
# Push local TroubleOps to https://github.com/tagmach11/TroubleOps
# Requires: gh logged in with Contents write on TroubleOps (see below).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
GH="${ROOT}/.tools/gh"
REPO="https://github.com/tagmach11/TroubleOps.git"

if [[ ! -x "$GH" ]]; then
  echo "Missing $GH — run from repo root after bootstrap." >&2
  exit 1
fi

if ! "$GH" auth status -h github.com >/dev/null 2>&1; then
  echo "GitHub login required. Run:" >&2
  echo "  $GH auth login -h github.com -p https -w" >&2
  echo "Or fine-grained PAT with Contents Read/Write on TroubleOps:" >&2
  echo "  $GH auth login --with-token   # paste token, Enter, Ctrl+D" >&2
  exit 1
fi

"$GH" auth setup-git
cd "$ROOT/.."
git remote set-url origin "$REPO"
git push -u origin main --force-with-lease
echo "Done: $REPO"
