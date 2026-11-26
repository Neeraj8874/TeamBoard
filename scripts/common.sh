#!/usr/bin/env bash
# Shared helpers for scripts/*.sh. Source it; do not execute it.

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SECRETS_DIR="$ROOT_DIR/.secrets"
KEYS_ENV_FILE="$SECRETS_DIR/keys.env"
MIN_GRADLE_JAVA_VERSION=17

die() {
  echo "error: $*" >&2
  exit 1
}

info() {
  echo "==> $*"
}

require_command() {
  command -v "$1" >/dev/null 2>&1 || die "'$1' is required but not installed. See docs/LOCAL_DEVELOPMENT.md."
}

require_env_file() {
  [[ -f "$ROOT_DIR/.env" ]] || die ".env not found. Run: cp .env.example .env (then edit the passwords)"
}

require_keys() {
  [[ -f "$KEYS_ENV_FILE" ]] || die "signing keys not found. Run: make keys"
}

# Exports every variable from .env and .secrets/keys.env into the environment.
load_env() {
  require_env_file
  require_keys
  set -a
  # shellcheck disable=SC1091
  source "$ROOT_DIR/.env"
  # shellcheck disable=SC1090
  source "$KEYS_ENV_FILE"
  set +a
}

# Gradle itself needs Java 17+; the build then provisions JDK 21 through its toolchain.
require_gradle_java() {
  local java_bin="java"
  [[ -n "${JAVA_HOME:-}" ]] && java_bin="$JAVA_HOME/bin/java"
  command -v "$java_bin" >/dev/null 2>&1 || die "Java not found. Install JDK 21 and set JAVA_HOME."
  local version
  version="$("$java_bin" -XshowSettings:properties -version 2>&1 | awk -F'= ' '/java.specification.version/ {print $2}')"
  if (( ${version%%.*} < MIN_GRADLE_JAVA_VERSION )); then
    die "Java $version found; Gradle needs ${MIN_GRADLE_JAVA_VERSION}+ (JDK 21 recommended). Set JAVA_HOME to a JDK 21."
  fi
}

compose() {
  require_command docker
  (cd "$ROOT_DIR" && docker compose "$@")
}

gradle() {
  require_gradle_java
  (cd "$ROOT_DIR/backend" && ./gradlew "$@")
}

# The frontend needs Node.js 20+ (see docs/LOCAL_DEVELOPMENT.md).
MIN_NODE_MAJOR=20

require_node() {
  require_command node
  require_command npm
  local major
  major="$(node -p 'process.versions.node.split(".")[0]')"
  (( major >= MIN_NODE_MAJOR )) || die "Node.js $(node --version) found; the frontend needs ${MIN_NODE_MAJOR}+."
}

# Runs npm in frontend/, installing dependencies first when they are missing.
npm_frontend() {
  require_node
  if [[ ! -d "$ROOT_DIR/frontend/node_modules" ]]; then
    (cd "$ROOT_DIR/frontend" && npm ci --no-audit --no-fund)
  fi
  (cd "$ROOT_DIR/frontend" && npm "$@")
}
