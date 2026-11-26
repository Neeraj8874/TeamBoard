#!/usr/bin/env bash
# Runs the SPA dev server on http://localhost:5173 (Mode B). Vite proxies /api, /oauth2 and
# /login/oauth2 to the host-run backend (`make backend`).
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
if [[ -f "$ROOT_DIR/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT_DIR/.env"
  set +a
fi
export TEAMBOARD_BACKEND_URL="http://localhost:${BACKEND_PORT:-8080}"
npm_frontend run dev
