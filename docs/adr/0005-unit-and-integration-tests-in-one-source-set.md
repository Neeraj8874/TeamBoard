# ADR-0005: Unit and integration tests share a source set; `build` requires Docker

- Status: Accepted
- Date: 2026-11-24

## Context
The spec wants test packages to mirror main packages exactly, `*Test` for unit tests and
`*IT` for integration tests, and integration tests on real Postgres (RLS) via
Testcontainers. A separate `integrationTest` source set would split each package's tests
across two trees.

## Decision
- One `src/test/java` tree. Gradle task `test` runs `*Test`; task `integrationTest` runs `*IT`.
- `check` (and therefore `build`) depends on both, plus the JaCoCo verification over the
  merged execution data.
- Integration tests use singleton containers (one Postgres, one Redis per JVM) and the same
  role init script as docker-compose.

## Consequences
- `make test` stays fast and Docker-free for the inner loop.
- `./gradlew build` fails without a reachable Docker daemon. This is intended, because the
  Definition of Done requires the integration tests to pass.
