#!/usr/bin/env bash
# Installs the repository's pre-commit hook through Husky (frontend/.husky/pre-commit): the
# backend Spotless check plus lint-staged (ESLint + Prettier) on staged frontend files.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
npm_frontend --version >/dev/null # installs frontend dependencies (incl. Husky) if missing
(cd "$ROOT_DIR" && frontend/node_modules/.bin/husky frontend/.husky)
info "Git hooks installed ($(git -C "$ROOT_DIR" config core.hooksPath))"
