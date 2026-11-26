#!/usr/bin/env bash
# Builds and starts the full stack in Docker (Mode A).
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
require_env_file
require_keys
load_env
compose up -d --build --wait
info "TeamBoard is up: app http://localhost:${FRONTEND_PORT:-5173}, API http://localhost:${BACKEND_PORT:-8080}/actuator/health, Mailpit http://localhost:${MAILPIT_UI_PORT:-8025}"
