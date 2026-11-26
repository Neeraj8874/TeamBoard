#!/usr/bin/env bash
# Playwright E2E against the running Docker stack (`make up`), which seeds the demo data.
# Every request reaches the backend from nginx's address, so the per-IP rate-limit buckets are
# reset first; otherwise a few local runs within an hour would exhaust the signup limit.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
if [[ -f "$ROOT_DIR/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT_DIR/.env"
  set +a
fi
export E2E_BASE_URL="${E2E_BASE_URL:-http://localhost:${FRONTEND_PORT:-5173}}"
export E2E_MAILPIT_URL="${E2E_MAILPIT_URL:-http://localhost:${MAILPIT_UI_PORT:-8025}}"
curl -fsS "$E2E_BASE_URL/healthz" >/dev/null || die "The stack is not running at $E2E_BASE_URL. Run: make up"
compose exec -T redis sh -c 'redis-cli --scan --pattern "tb:rl:*" | xargs -r redis-cli del' >/dev/null
npm_frontend exec -- playwright install chromium
npm_frontend run e2e -- "$@"
