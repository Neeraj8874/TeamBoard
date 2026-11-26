#!/usr/bin/env bash
# Runs the backend on the host with the dev profile (Mode B). Needs `make infra` and `make keys`.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
load_env
export TEAMBOARD_JWT_KEY_DIR="$SECRETS_DIR/jwt"
# The host ports chosen in .env for the Docker infra are what the host-run backend must use.
export TEAMBOARD_DB_PORT="${POSTGRES_PORT:-5432}"
export TEAMBOARD_REDIS_PORT="${REDIS_PORT:-6379}"
export TEAMBOARD_PORT="${BACKEND_PORT:-8080}"
export TEAMBOARD_MAIL_PORT="${MAILPIT_SMTP_PORT:-1025}"
gradle bootRun --args="--spring.profiles.active=dev"
