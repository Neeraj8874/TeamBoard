#!/usr/bin/env bash
# Starts PostgreSQL, Redis and Mailpit only (Mode B: run the backend from your IDE).
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
require_env_file
compose -f docker-compose.infra.yml up -d --wait
info "Infrastructure is up (ports: see .env and docs/LOCAL_DEVELOPMENT.md)"
