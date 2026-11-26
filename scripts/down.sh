#!/usr/bin/env bash
# Stops every container of the stack. Data volumes are kept (see reset-db.sh).
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
compose down
