#!/usr/bin/env bash
# Follows logs of all services, or of the services given as arguments.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
compose logs -f --tail=200 "$@"
