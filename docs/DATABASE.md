# Database

PostgreSQL 16. The schema is managed exclusively by Flyway (`backend/src/main/resources/db/migration`).
Hibernate runs with `ddl-auto: validate` and never changes the schema.

## Roles and grants (ADR-0003)

| Role | Created by | Privileges | Used by |
|------|-----------|-----------|---------|
| `postgres` | the Postgres image | superuser | the init script only; never by the application |
| `teamboard_owner` | `docker/postgres/init/01-create-roles.sh` | owns the database and the `public` schema; `NOSUPERUSER NOCREATEROLE NOBYPASSRLS` | Flyway (`spring.flyway.user`) |
| `teamboard_app` | same script | `CONNECT` on the database, `USAGE` on the schema, plus **only** the per-table grants each migration gives it; `NOSUPERUSER NOBYPASSRLS NOINHERIT` | the application (`spring.datasource.username`) |

Why two roles: PostgreSQL never applies Row-Level Security to a table's owner (unless
`FORCE ROW LEVEL SECURITY` is set) or to superusers. Connecting as a non-owner,
non-bypass role is what makes the Phase 2 RLS policies real defence in depth.

`V1__baseline.sql` refuses to run if the app role is missing, is the migration user, or
has `SUPERUSER`/`BYPASSRLS`. It then revokes `CREATE` on `public` from `PUBLIC` and grants
the app role `USAGE`. There are **no default privileges**: every migration that creates a
table must `GRANT` exactly what the app needs (the audit log gets `SELECT, INSERT` only).

Verified by `TeamBoardApplicationIT`: the app connects as `teamboard_app`, cannot bypass
RLS, cannot `CREATE TABLE`, and cannot read `flyway_schema_history`. Flyway's history
records `teamboard_owner` as the installer.

## Migrations

| Version | Purpose |
|---------|---------|
| V1 `baseline` | Role sanity checks, schema hardening, `USAGE` grant |
| V2 `users_and_auth_tokens` | `users`, `refresh_tokens`, `verification_tokens`, indexes, grants |
| V3 `tenancy_projects_tasks_comments` | `organizations`, `memberships`, `projects`, `tasks`, `comments`; composite same-org FKs; `app_current_org_id()` / `app_current_user_id()`; RLS policies; grants |
| V4 `invitations_and_role_management` | `invitations` (RLS); `invitation_org_id()` `SECURITY DEFINER` lookup; per-command RLS policies on `memberships`; `UPDATE (role), DELETE` on `memberships` |
| V5 `mfa_oauth_email_change_org_deletion` | MFA columns on `users`; `mfa_backup_codes`; `oauth_accounts`; `verification_tokens.new_email` + `EMAIL_CHANGE`; per-command RLS on `organizations`; `DELETE` on `organizations` |
| V6 `api_keys_audit_log_super_admin` | `users.is_super_admin` with column-level `INSERT`/`UPDATE` grants that exclude it; `api_keys` (RLS) and the `api_key_org_id()` definer lookup; `audit_log` (RLS, append-only trigger, `SELECT, INSERT` only) |

### Workflow

1. Add `V<n>__<snake_case_description>.sql`. Never edit a migration that has been applied
   anywhere. Fix forward with a new version.
2. In the same file: `GRANT` the minimum privileges to `${app_role}`, add `(org_id, …)`
   indexes on tenant tables, and enable RLS with policies (Phase 2+).
3. Run `make test-it`. The integration tests migrate a fresh Postgres in Testcontainers.
4. Locally, Flyway runs on backend start-up. `make reset-db` starts from scratch.

`${app_role}` is a Flyway placeholder bound to `spring.datasource.username`, so migrations
never hard-code the runtime role name.

## ER diagram

Every table of the spec's domain model (Phases 1–5).

```mermaid
erDiagram
    users ||--o{ memberships : "belongs via"
    organizations ||--o{ memberships : "has"
    organizations ||--o{ projects : "owns"
    projects ||--o{ tasks : "contains"
    tasks ||--o{ comments : "has"
    memberships |o--o{ tasks : "assignee (same org)"
    organizations ||--o{ invitations : "sends"
    users ||--o{ invitations : "invited_by / accepted_by"
    users ||--o{ refresh_tokens : "has sessions"
    users ||--o{ verification_tokens : "is sent"
    users ||--o{ mfa_backup_codes : "holds"
    users ||--o{ oauth_accounts : "signs in via"
    organizations ||--o{ api_keys : "issues"
    users ||--o{ api_keys : "created_by (acts as)"
    organizations |o..o{ audit_log : "org_id (no FK: outlives the org)"
    refresh_tokens |o--o| refresh_tokens : "replaced_by"

    users {
        uuid id PK
        varchar email "lower-case; unique among live rows"
        varchar password_hash "nullable (OAuth-only accounts)"
        varchar name
        timestamptz email_verified_at
        int failed_login_count
        timestamptz locked_until
        timestamptz created_at
        timestamptz updated_at
        timestamptz deleted_at "soft delete"
        bigint version
        boolean mfa_enabled
        varchar mfa_secret "AES-256-GCM 'v1:...'"
        bigint mfa_last_used_step "TOTP replay guard"
        boolean is_super_admin "not writable by the app role"
    }
    api_keys {
        uuid id PK
        uuid org_id FK
        varchar name
        varchar prefix "12 base32 chars, unique"
        varchar key_hash "SHA-256 hex of the whole key"
        text_array scopes "permission codes, at least one"
        uuid created_by FK
        timestamptz created_at
        timestamptz last_used_at
        timestamptz expires_at
        timestamptz revoked_at
    }
    audit_log {
        uuid id PK
        uuid org_id "nullable: platform entry"
        uuid actor_user_id
        uuid actor_api_key_id
        uuid impersonator_id
        varchar action "e.g. MEMBER_ROLE_CHANGED"
        varchar resource_type
        varchar resource_id
        jsonb metadata "object; never secrets or emails"
        varchar ip
        varchar user_agent
        timestamptz created_at
    }
    mfa_backup_codes {
        uuid id PK
        uuid user_id FK
        varchar code_hash "SHA-256 hex"
        timestamptz created_at
        timestamptz used_at
    }
    oauth_accounts {
        uuid id PK
        uuid user_id FK
        varchar provider "google | github"
        varchar provider_user_id "stable subject"
        varchar email "verified, at link time"
        timestamptz linked_at
    }
    organizations {
        uuid id PK "the tenant id"
        varchar name
        varchar slug "unique"
        uuid owner_id FK
    }
    memberships {
        uuid id PK
        uuid org_id FK
        uuid user_id FK
        varchar role "OWNER|ADMIN|MEMBER|VIEWER; one OWNER per org"
        timestamptz joined_at
    }
    projects {
        uuid id PK
        uuid org_id FK
        varchar name
        varchar description
        uuid created_by FK
        timestamptz archived_at
    }
    tasks {
        uuid id PK
        uuid org_id
        uuid project_id "FK (project_id, org_id)"
        varchar title
        varchar status "TODO|IN_PROGRESS|DONE"
        uuid assignee_id "FK (org_id, assignee_id) → memberships"
        date due_date
        uuid created_by FK
        bigint version "optimistic lock"
    }
    comments {
        uuid id PK
        uuid org_id
        uuid task_id "FK (task_id, org_id)"
        uuid author_id FK
        varchar body
    }
    invitations {
        uuid id PK
        uuid org_id FK
        varchar email "lower-case"
        varchar role "ADMIN|MEMBER|VIEWER (never OWNER)"
        varchar token_hash "SHA-256 hex, unique"
        uuid invited_by FK
        timestamptz created_at
        timestamptz expires_at
        timestamptz accepted_at
        uuid accepted_by FK
        timestamptz revoked_at
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        uuid family_id "= session id (sid)"
        varchar token_hash "SHA-256 hex, unique"
        varchar ip_address
        varchar user_agent
        timestamptz created_at
        timestamptz session_started_at
        timestamptz last_used_at
        timestamptz expires_at
        timestamptz revoked_at
        uuid replaced_by FK
    }
    verification_tokens {
        uuid id PK
        uuid user_id FK
        varchar type "EMAIL_VERIFY | PASSWORD_RESET | EMAIL_CHANGE"
        varchar new_email "EMAIL_CHANGE only"
        varchar token_hash "SHA-256 hex, unique"
        timestamptz created_at
        timestamptz expires_at
        timestamptz used_at
    }
```

### Tables

| Table | Purpose | Notes |
|-------|---------|-------|
| `users` | Accounts | `CHECK (email = lower(email))`; partial unique index `users_email_active_key ON (email) WHERE deleted_at IS NULL`; lockout state per the spec's domain model. MFA: `mfa_enabled ⇒ mfa_secret IS NOT NULL`; `mfa_secret` must be ciphertext (`LIKE 'v1:%'`); `mfa_last_used_step` rejects replayed TOTP codes. Not tenant-owned: users exist across orgs. |
| `mfa_backup_codes` | One-time backup codes | SHA-256 hash only (`CHECK` hex); unique `(user_id, code_hash)`; `used_at` set by a conditional update (single use under concurrency). |
| `oauth_accounts` | Linked provider accounts | Unique `(provider, provider_user_id)` (a provider account has one owner) and `(user_id, provider)` (one link per provider); provider id format checked; never updated (no grant). |
| `refresh_tokens` | One row per issued refresh token; a family is a session | Only the SHA-256 hash is stored (`CHECK` enforces hex). Indexes: `family_id`; `user_id WHERE revoked_at IS NULL` (sessions page); `expires_at` (purge). `replaced_by` links rotation and is `ON DELETE SET NULL`. `session_started_at` (not in the spec's model) carries the absolute session cap. |
| `verification_tokens` | Single-use emailed tokens | Hash only; `type` checked; `new_email` present exactly for `EMAIL_CHANGE`; partial index on outstanding `(user_id, type) WHERE used_at IS NULL`. |
| `organizations` | Tenants | Unique `slug`. RLS: visible in its own tenant context or to members; updated or deleted only in its tenant. Deleting cascades to memberships, invitations, projects, tasks, comments. |
| `memberships` | User ↔ org with role | Unique `(org_id, user_id)`; partial unique index `memberships_one_owner_per_org ON (org_id) WHERE role = 'OWNER'`; index on `user_id`. RLS: read own rows or the current tenant; write only in the current tenant. |
| `invitations` | Pending, accepted and revoked invitations | Hash only (`CHECK` hex); `role` never OWNER; `email` lower-case; accepted ⇔ `accepted_by`; never both accepted and revoked; partial unique index `invitations_one_outstanding_per_email ON (org_id, email) WHERE accepted_at IS NULL AND revoked_at IS NULL`; index `(org_id, created_at DESC)`. |
| `api_keys` | Org-scoped API keys (ADR-0021) | Hash only (`CHECK` hex); unique `prefix` (`CHECK` `^[a-z2-7]{12}$`); at least one scope; expiry after creation; index `(org_id, created_at DESC)`. Only `last_used_at` and `revoked_at` are updatable; never deleted by the app. |
| `audit_log` | Append-only audit trail (ADR-0023) | `org_id` nullable, no FK; `action` format checked; `metadata` must be a JSON object; indexes `(org_id, created_at DESC)`, platform `(created_at DESC) WHERE org_id IS NULL`, `(actor_user_id, created_at DESC)`. Triggers reject `UPDATE`, `DELETE` and `TRUNCATE` for every role. |
| `projects` | Tenant-owned | `UNIQUE (id, org_id)` as the target of the tasks FK; index `(org_id, name)`. |
| `tasks` | Tenant-owned | Composite FKs to `projects (id, org_id)` and `memberships (org_id, user_id)` (`ON DELETE SET NULL (assignee_id)`, PG 15+); indexes `(org_id, project_id, status)`, `(org_id, assignee_id)`; `version` for optimistic locking. |
| `comments` | Tenant-owned | Composite FK to `tasks (id, org_id)`; index `(org_id, task_id, created_at)`. |

### Row-Level Security (ADR-0014)

`app_current_org_id()` and `app_current_user_id()` read the transaction-local settings
`app.current_org_id` / `app.current_user_id` (set by `TenantAwareTransactionManager`) and
return NULL when unset, which matches no row.

| Table | Policy |
|-------|--------|
| `projects`, `tasks`, `comments`, `invitations`, `api_keys` | `USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id())` |
| `audit_log` (V6) | SELECT `USING (org_id IS NOT DISTINCT FROM app_current_org_id())`; INSERT `WITH CHECK` the same: a tenant transaction sees and writes only its org's entries, a transaction without a tenant only platform entries. No UPDATE/DELETE policy (and no grant). |
| `memberships` (V4, one policy per command) | SELECT `USING (org_id = app_current_org_id() OR user_id = app_current_user_id())`; INSERT `WITH CHECK (org_id = …)`; UPDATE `USING/WITH CHECK (org_id = …)`; DELETE `USING (org_id = …)` |
| `organizations` (V5, one policy per command) | SELECT `USING (id = app_current_org_id() OR EXISTS (membership of app_current_user_id()))`; INSERT `WITH CHECK (id = …)`; UPDATE `USING/WITH CHECK (id = …)`; DELETE `USING (id = …)` |

The policies bind `teamboard_app` because it owns no table and has `NOBYPASSRLS`.

**`invitation_org_id(token_hash)`** (V4) is the one deliberate exception: a `SECURITY DEFINER`
SQL function, owned by `teamboard_owner`, with `search_path` pinned and `EXECUTE` granted only to
the app role. It returns the org id of a *pending* invitation whose hash matches exactly, and
nothing else (ADR-0016). The invitee is not a member yet, so RLS would otherwise hide the row.
**`api_key_org_id(prefix)`** (V6) follows the same pattern for API-key authentication: the org id
of the unrevoked, unexpired key with that exact prefix, and nothing else (ADR-0021).
`TenantIsolationIT` checks them with raw SQL that bypasses every application-level filter.

### Runtime grants

| Table | `teamboard_app` privileges | Why not more |
|-------|---------------------------|--------------|
| `users` | `SELECT`; `INSERT` and `UPDATE` on every column **except `is_super_admin`** (V6) | Users are soft-deleted; no `DELETE`. The app cannot make anyone super-admin |
| `refresh_tokens` | `SELECT, INSERT, UPDATE, DELETE` | `DELETE` for the expiry purge job |
| `verification_tokens` | `SELECT, INSERT, UPDATE, DELETE` | `DELETE` for the expiry purge job |
| `organizations` | `SELECT, INSERT, UPDATE, DELETE` | `DELETE` only reachable through the owner's re-authenticated org deletion; RLS limits it to the bound tenant |
| `mfa_backup_codes` | `SELECT, INSERT, UPDATE, DELETE` | Codes are replaced and deleted on regeneration and disable |
| `oauth_accounts` | `SELECT, INSERT, DELETE` | Links are never edited, only made and removed |
| `memberships` | `SELECT, INSERT, UPDATE (role), DELETE` | Only the `role` column is updatable |
| `invitations` | `SELECT, INSERT, UPDATE` | No `DELETE`: revoked and accepted invitations stay as history |
| `projects`, `tasks`, `comments` | `SELECT, INSERT, UPDATE, DELETE` | – |
| `api_keys` | `SELECT, INSERT, UPDATE (last_used_at, revoked_at)` | Keys are immutable apart from usage and revocation; they go with their org |
| `audit_log` | `SELECT, INSERT` | Append-only (plus a trigger that also binds the owner) |

Expired tokens are deleted daily by `ExpiredTokenPurgeJob` (`teamboard.auth.purge-cron`),
which also drops the IP addresses and user agents they recorded.
