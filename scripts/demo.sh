#!/usr/bin/env bash
# Self-checking security demo against the running stack (make up). See docs/DEMO.md.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
require_node
if [[ -f "$ROOT_DIR/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT_DIR/.env"
  set +a
fi
node "$ROOT_DIR/scripts/demo.mjs" "${1:-http://localhost:${FRONTEND_PORT:-5173}}"
