#!/usr/bin/env bash
# Unit, slice and architecture tests (no Docker needed), then the frontend tests (Vitest).
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
gradle test "$@"
npm_frontend test
