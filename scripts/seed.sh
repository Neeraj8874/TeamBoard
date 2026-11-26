#!/usr/bin/env bash
# Loads the demo data (dev profile only; idempotent). The backend seeds on start-up, so this
# restarts the Docker backend and waits until it is healthy. In Mode B, restart `make backend`.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
require_env_file
require_keys
load_env
[[ "${TEAMBOARD_DOCKER_PROFILE:-dev}" == "dev" ]] || die "Demo data exists only in the dev profile (TEAMBOARD_DOCKER_PROFILE=dev)."
compose up -d --wait backend
compose restart backend
compose up -d --wait backend
info "Demo data loaded. Accounts: docs/LOCAL_DEVELOPMENT.md#6-demo-accounts (password TeamBoard-demo-2026)"
