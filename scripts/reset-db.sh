#!/usr/bin/env bash
# DESTROYS the local database volume and recreates an empty, migrated-on-next-start database.
# Pass --yes to skip the confirmation prompt.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
require_env_file
if [[ "${1:-}" != "--yes" ]]; then
  read -r -p "This deletes ALL local TeamBoard database data. Type \"reset\" to continue: " answer
  [[ "$answer" == "reset" ]] || die "aborted"
fi
compose -f docker-compose.infra.yml rm --stop --force postgres
docker volume rm --force teamboard_postgres-data >/dev/null
compose -f docker-compose.infra.yml up -d --wait postgres
info "Database recreated. Flyway migrates it the next time the backend starts."
