#!/usr/bin/env bash
# Integration tests against PostgreSQL and Redis in Testcontainers (Docker required).
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
require_command docker
gradle integrationTest "$@"
