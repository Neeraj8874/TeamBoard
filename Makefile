# One-word commands for local development. Every target delegates to scripts/*.sh
# (PowerShell equivalents: scripts/*.ps1), so behaviour is defined in one place.

SHELL := /usr/bin/env bash
.DEFAULT_GOAL := help
.PHONY: help keys rotate-keys up down infra backend frontend seed e2e demo reset-db build test test-it lint format logs hooks

help: ## Show this help
	@awk 'BEGIN {FS = ":.*## "} /^[a-zA-Z_-]+:.*## / {printf "  \033[36m%-12s\033[0m %s\n", $$1, $$2}' $(MAKEFILE_LIST)

keys: ## Generate JWT signing keys and the MFA encryption key into ./.secrets (idempotent)
	@scripts/keys.sh

rotate-keys: ## Rotate the JWT signing key (previous key stays valid for verification)
	@scripts/keys.sh --rotate

up: ## Mode A: build and start the full stack in Docker
	@scripts/up.sh

down: ## Stop all containers (data volumes are kept)
	@scripts/down.sh

infra: ## Mode B: start only Postgres, Redis and Mailpit in Docker
	@scripts/infra.sh

backend: ## Mode B: run the backend on the host (dev profile, hot reload via your IDE)
	@scripts/backend.sh

frontend: ## Mode B: run the SPA dev server on :5173 (proxies /api to the host backend)
	@scripts/frontend.sh

seed: ## Load the demo accounts and data (dev profile; idempotent; restarts the Docker backend)
	@scripts/seed.sh

e2e: ## Playwright end-to-end tests against the running stack (`make up` first)
	@scripts/e2e.sh

demo: ## Self-checking security tour against the running stack (docs/DEMO.md)
	@scripts/demo.sh

reset-db: ## DESTROY the local database and recreate it empty (asks for confirmation)
	@scripts/reset-db.sh

build: ## Full backend build: all tests, static analysis, coverage gate (needs Docker)
	@source scripts/common.sh && gradle build

test: ## Backend unit/architecture tests + frontend Vitest (no Docker needed)
	@scripts/test.sh

test-it: ## Integration tests with Testcontainers (needs Docker)
	@scripts/test-it.sh

lint: ## Backend: Spotless, Checkstyle, PMD, SpotBugs. Frontend: Prettier, ESLint, tsc
	@scripts/lint.sh

format: ## Auto-format backend (google-java-format) and frontend (Prettier) sources
	@scripts/format.sh

logs: ## Follow container logs (e.g. `make logs` or `scripts/logs.sh backend`)
	@scripts/logs.sh

hooks: ## Install the git pre-commit hook (Husky: Spotless + lint-staged)
	@scripts/install-hooks.sh
