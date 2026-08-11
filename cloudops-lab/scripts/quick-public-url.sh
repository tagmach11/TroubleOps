#!/usr/bin/env bash
# Expose local TroubleOps (default :8080) via Cloudflare quick tunnel for smoke tests.
set -euo pipefail
PORT="${1:-8080}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BIN="$ROOT/.tools/cloudflared"
ARCH="$(uname -m)"
case "$ARCH" in
  arm64) CF_ARCH=darwin-arm64 ;;
  x86_64) CF_ARCH=darwin-amd64 ;;
  *) echo "Unsupported arch: $ARCH" >&2; exit 1 ;;
esac

if [[ ! -x "$BIN" ]]; then
  mkdir -p "$ROOT/.tools"
  TMP="$(mktemp -d)"
  curl -fsSL "https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-${CF_ARCH}.tgz" -o "$TMP/cf.tgz"
  tar -xzf "$TMP/cf.tgz" -C "$TMP"
  mv "$TMP/cloudflared" "$BIN"
  chmod +x "$BIN"
  rm -rf "$TMP"
fi

if ! curl -fsS "http://127.0.0.1:${PORT}/dashboard" >/dev/null; then
  echo "Start TroubleOps first: cd cloudops-lab && ./scripts/env.sh mvn spring-boot:run" >&2
  exit 1
fi

echo "Public URL (Ctrl+C to stop tunnel):"
exec "$BIN" tunnel --url "http://127.0.0.1:${PORT}"
