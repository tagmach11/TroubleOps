#!/usr/bin/env bash
# Quick start helper for SecureOffice AI PHASE 1
set -euo pipefail
cd "$(dirname "$0")/.."

if [[ ! -f .env ]]; then
  cp .env.example .env
  echo "Created .env from .env.example — change secrets before production use."
fi

if ! command -v docker >/dev/null 2>&1; then
  echo "Docker가 없습니다. Docker Desktop을 설치한 뒤 다시 실행하세요."
  exit 1
fi

docker compose up --build "$@"
