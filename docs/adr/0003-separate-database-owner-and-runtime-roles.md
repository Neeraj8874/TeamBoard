# ADR-0003: Separate database owner and runtime roles; explicit per-table grants

- Status: Accepted
- Date: 2026-11-24

## Context
Row-Level Security (Phase 2) is the last line of tenant isolation. PostgreSQL does not apply
RLS to a table's owner (without `FORCE ROW LEVEL SECURITY`) or to roles with `SUPERUSER`
or `BYPASSRLS`. If the application connected as the owner, every RLS test would pass
vacuously in production. The audit log must also be append-only at the DB level.

## Decision
- Three roles: `postgres` (bootstrap only), `teamboard_owner` (owns the DB and schema, runs
  Flyway, not superuser), and `teamboard_app` (runtime; `NOSUPERUSER NOBYPASSRLS NOINHERIT`,
  owns nothing).
- Roles are created by `docker/postgres/init/01-create-roles.sh`. The same script runs in
  docker-compose and in Testcontainers.
- Spring uses `teamboard_app`; Flyway uses `spring.flyway.user=teamboard_owner`.
- `V1__baseline.sql` aborts if the runtime role is missing, equals the migration user, or
  can bypass RLS. `CREATE` on `public` is revoked from `PUBLIC`.
- **No `ALTER DEFAULT PRIVILEGES`.** Each migration grants exactly what the app needs per
  table (e.g. `audit_log`: `SELECT, INSERT` only).

## Consequences
- Two credentials to manage per environment.
- A forgotten `GRANT` fails loudly in integration tests, which is preferable to over-granting.
- Integration tests assert the role model (`TeamBoardApplicationIT`).
