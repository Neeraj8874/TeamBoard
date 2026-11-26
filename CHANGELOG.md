# Changelog

All notable changes to this project are documented here. Format:
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added: Phase 7 (hardening and docs)
- **Demo data** (dev profile only, idempotent): Acme Corp and Globex Inc with one account per role,
  an MFA account with a documented TOTP secret, a super-admin, projects, tasks and comments;
  `make seed`. `prod` refuses to start with seeding enabled.
- **Playwright E2E** (`frontend/e2e`, `make e2e`, CI `e2e` job): onboarding with an invited member
  whose limits hold in the UI and the API; MFA enrollment and login; refresh cookie, tenant
  isolation, seeded MFA and super-admin impersonation on the demo data.
- **`make demo`**: a 20-step self-checking security tour (`scripts/demo.mjs`) and `docs/DEMO.md`.
- `MassAssignmentIT` (every body endpoint × privileged fields), `DemoDataSeederIT`.
- `docs/SECURITY.md`: STRIDE threat model, OWASP Top 10, secrets and key rotation, dependency
  status, reporting policy, residual risks.

### Fixed
- A deliberate sign-out no longer sends the next sign-in back to the previous user's page.

### Security
- Patched transitive versions: Tomcat 10.1.60, Netty 4.1.138.Final, Jackson 2.21.9, Log4j API
  2.25.5 (OSV scan). Two non-applicable Spring Framework 6.2 advisories suppressed with reasons.

### Added: Phase 6 (frontend)
- **React SPA** (`frontend/`): Vite 6, React 18, strict TypeScript, Tailwind, TanStack Query,
  react-hook-form + zod, React Router 7. Every page of the spec: signup, login, MFA challenge,
  verify email, forgot/reset password, OAuth callback (with explicit account linking), email
  change confirmation, org list and switcher, projects, project board, task detail with comments,
  members and invitations, invitation acceptance, roles overview, org settings (rename, transfer,
  delete), API keys, audit log, account security (password, email, MFA with QR code and backup
  codes, sessions, linked providers), super-admin users with impersonation, platform audit log.
- **Session handling** (ADR-0024): access tokens in memory only, silent refresh on load / before
  expiry / on 401, single-flight refresh shared by concurrent requests, retry once, sign-in
  redirect that returns to the page; impersonation tokens never refreshed; query cache cleared on
  every identity change; persistent impersonation banner; sudo-mode dialog that retries the
  action.
- **Permission-aware UI**: `usePermission()`, `<Can>` from `GET /api/orgs/{orgId}/me/permissions`.
- **Types generated from the OpenAPI document**; `OpenApiContractIT` + `npm run check:api` keep
  them current.
- ESLint (strict type-checked, react-hooks, jsx-a11y strict, feature isolation, no browser
  storage), Prettier, Husky + lint-staged, Vitest + RTL + MSW tests.
- nginx image (non-root, read-only, strict CSP, same-origin proxy), compose `frontend` service on
  `127.0.0.1:5173`, `make frontend`, CI `frontend` job (verify, `npm audit`, image build).

### Changed
- `GET /api/users/me` includes `superAdmin`.
- OAuth callback URLs are on the SPA origin (`http://localhost:5173/login/oauth2/code/{provider}`).
- `make test`, `make lint` and `make format` cover the frontend too (Node 20 required).

### Added: Phase 5 (machine and admin access)
- **API keys** (`/api/orgs/{orgId}/api-keys`): `tb_live_<prefix>_<secret>` shown once, SHA-256
  stored, `X-API-Key` header, scopes ⊆ the creator's permissions (never `apikey:manage`,
  `org:delete`, `org:transfer-ownership`), optional expiry, revocation, usage tracking. Keys go
  through the same `@RequirePermission` check, as their creator's current role narrowed to their
  scopes; creation needs sudo mode.
- **Audit log**: every `SecurityEvent` is written after commit (failures also after rollback) in
  its own transaction, with actor, API key and impersonator from the security context. Deletes
  of projects, tasks and comments are now audited. `GET /api/orgs/{orgId}/audit-log`
  (`audit:read`) and `GET /api/admin/audit-log` (super-admin). Append-only: no update/delete
  grant, plus a trigger that also binds the owner.
- **Super-admin and impersonation**: DB flag the app cannot write; `/api/admin/users` list and
  detail; impersonation tokens with the RFC 8693 `act` claim, at most 30 minutes, reason + sudo
  mode, closed to security settings (`@NotWhileImpersonating`), every request audited, ended by
  `DELETE /api/impersonation/current` or the super-admin's logout.
- Actuator `metrics` for super-admins; `@RequireUser` / `@RequireSuperAdmin` annotations; V6
  migration; ADR-0021…0023.

### Fixed
- `POST /api/orgs/{orgId}/projects` read the caller from the authentication principal; it now
  uses `CurrentActor` (an ArchUnit rule forbids the pattern on org-scoped endpoints).

### Added: Phase 4 (advanced authentication)
- **OAuth sign-in** with Google (OIDC) and GitHub: PKCE (S256), state and nonce; the pending
  request lives in Redis bound to an HttpOnly cookie (login-CSRF defence); a one-time 60 s code
  handed to the SPA and bound to the browser by a second cookie; `POST /api/auth/oauth/exchange`
  (CSRF + Origin), `GET /api/auth/oauth/providers`; one `OAuthUserInfoExtractor` per provider;
  provider tokens discarded. Accounts are created only from verified emails; linking an existing
  account requires its password (`POST /api/auth/oauth/link`) and emails the owner; listing and
  unlinking (never the last sign-in method).
- **TOTP MFA**: RFC 6238 in the domain, enrollment confirmed with a code, 10 single-use backup
  codes (80 bits, SHA-256), two-step login with an opaque 5-minute `mfa_pending` token
  (`POST /api/auth/mfa/verify`), replay protection by last used time step, shared lockout
  counter, AES-256-GCM `AttributeConverter` for secrets, other sessions end when MFA is enabled,
  email notice when disabled.
- **Sudo mode** requires every factor (`{password?, code?}`) and now guards org deletion,
  password and email changes, MFA enrollment/backup codes/disable and OAuth unlinking. Any
  completed sign-in (incl. OAuth) counts as fresh.
- **Password change** (`PUT /api/users/me/password`) and **email change** (link to the new
  address, notice to the old one, old links invalidated, no enumeration).
- **Org deletion** (`DELETE /api/orgs/{orgId}`): owner + sudo, cascade, cached roles evicted.
- V5 migration: MFA columns, `mfa_backup_codes`, `oauth_accounts`, `EMAIL_CHANGE` tokens,
  per-command RLS on `organizations`, `DELETE` grant.
- `GET /api/users/me` returns `hasPassword` and `mfaEnabled`; new rate-limit policies; log
  masking of `mfaToken`, `linkToken`, `code_verifier`; `409 conflict` for constraint races.
- ADR-0018, ADR-0019, ADR-0020.

### Added: Phase 3 (invitations and role management)
- Invitations: `POST/GET /api/orgs/{orgId}/invitations`, `DELETE …/{invitationId}`,
  `POST /api/invitations/accept`. 72 h, single use, SHA-256-hashed token in the link fragment;
  a re-invite supersedes the old link; acceptance needs a verified email equal to the invited
  one; 30 invitations per inviter per hour.
- Role changes and removal: `PATCH` / `DELETE /api/orgs/{orgId}/members/{userId}` under
  `RoleAssignmentPolicy` (one OWNER, no self-change, ADMIN grants and manages only
  MEMBER/VIEWER), re-checked on row-locked current roles.
- Ownership transfer: `POST /api/orgs/{orgId}/ownership-transfer` (owner only; old owner
  becomes ADMIN).
- Sudo mode: `@RequiresRecentAuth` (10-minute window per session, Redis) and
  `POST /api/sessions/current/reauthenticate`, rate-limited, with failures counted towards
  the lockout.
- Flyway `V4`: `invitations` with RLS, `invitation_org_id()` `SECURITY DEFINER` lookup,
  per-command RLS policies on `memberships`, `UPDATE (role), DELETE` grants.
- Security events for role changes, removals, invitations, acceptance, transfers and
  re-authentication (security log; audit table in Phase 5).
- Tests: authorization matrix grows to 150 cases; `InvitationIT`, `MemberManagementIT`,
  `OwnershipTransferIT`, `ReauthenticationIT`; new RLS tests; ArchUnit rule for
  `@RequiresRecentAuth`.
- Docs: ADR-0015 (role rules), ADR-0016 (acceptance across tenants), ADR-0017 (sudo mode);
  AUTHORIZATION.md §6–8, AUTHENTICATION.md §11, API.md, DATABASE.md.

### Fixed
- Membership writes no longer cache a role before the transaction commits; every write evicts
  the cache immediately and again after completion.

### Added: Phase 2 (multi-tenancy and RBAC)
- Organizations (tenants): create (verified email required; creator becomes OWNER), list mine,
  read, rename, `GET /api/orgs/{orgId}/me/permissions`; members list.
- Central `Permission` catalogue (23 permissions, codes like `task:update`) and the
  `RolePermissions` matrix for OWNER / ADMIN / MEMBER / VIEWER.
- `@RequirePermission` (any-of) backed by an `AuthorizationManager<MethodInvocation>` that
  resolves the caller's role from the database (Redis-cached, evicted on change); non-members
  get 404, members without the permission 403.
- `TaskPolicy` / `CommentPolicy` for `*_OWN` permissions.
- Tenant isolation in three layers: `findByIdAndOrgId`-only repositories (ArchUnit-enforced),
  a Hibernate `tenantFilter` on `TenantScopedEntity`, and PostgreSQL RLS policies fed by
  transaction-local `set_config` from `TenantAwareTransactionManager`.
- Projects, tasks (optimistic locking, status filter, member-only assignees) and comments.
- Flyway `V3`: tenant tables, composite same-org foreign keys, one-OWNER-per-org index, RLS.
- `409` mapping for concurrent updates.
- Tests: 120-case authorization matrix, IDOR and RLS-bypass tests, tenancy ArchUnit rules.
- Docs: AUTHORIZATION.md, API.md (orgs, projects, tasks, comments), ADR-0012…0014.

### Added: Phase 1 (core authentication)
- Signup with email verification (24 h single-use links in the URL fragment), resend, and an
  owner notice instead of an error for already-registered emails.
- Password policy: 12–128 characters, ~30,000-entry breached-password block-list, not the
  email. Argon2id (m=19 MiB, t=2, p=1) in `DelegatingPasswordEncoder`, re-hashing on login.
- Login through `AuthenticationManager` + `DaoAuthenticationProvider`; one generic error for
  unknown email, wrong password and locked account; lockout after 5 failures for 15 min
  (row-locked counter, owner notified).
- RS256 access tokens (15 min; `sub`, `sid`, `jti`; `typ: at+jwt`; no roles) with explicit
  validation of algorithm, `kid`, type, issuer, audience, expiry, subject and revoked session.
- Opaque refresh tokens (SHA-256 at rest, `HttpOnly; Secure; SameSite=Strict;
  Path=/api/auth/refresh`), rotation, family reuse detection with immediate access-token
  revocation, 7-day sliding / 30-day absolute lifetime.
- Sessions API: list, revoke one, logout, logout everywhere.
- Password reset (30 min) that revokes every session and lifts lockout.
- Filter chains `/api/auth/**` (Origin check + double-submit CSRF on refresh) and `/api/**`
  (JWT resource server); CORS allow-list with credentials only on the auth chain.
- Bucket4j + Redis rate limits per IP (`@RateLimited`, `RateLimit-*` headers) and per account;
  `429` with `Retry-After`.
- Response-time floor on enumeration-sensitive endpoints; asynchronous emails after commit.
- Security events in the `teamboard.security` log (`SECURITY_TOKEN_REUSE`, `ACCOUNT_LOCKED`, …).
- Flyway `V2__users_and_auth_tokens`; daily purge of expired tokens.
- Unknown JSON properties are rejected (mass-assignment protection).
- Docs: AUTHENTICATION.md, API.md, ADR-0007…0011; tests: 199 unit, 98 integration
  (JWT attacks, reuse, CSRF, enumeration, brute force, rate limits, sessions, reset).

### Added: Phase 0 (foundation)
- Gradle 9.8 (Kotlin DSL) backend on Spring Boot 3.5.16 / Java 21, with Foojay toolchain provisioning.
- Build gates: Spotless (google-java-format), Checkstyle, PMD 7, SpotBugs + find-sec-bugs,
  ArchUnit, JaCoCo (≥ 85 % on security-critical packages over merged unit + integration runs).
- Separate `test` (`*Test`) and `integrationTest` (`*IT`, Testcontainers Postgres 16 + Redis 7) tasks.
- Deny-by-default security: actuator chain (`health`/`info` only), springdoc chain (only when
  enabled, GET only), catch-all `denyAll`; RFC 7807 401/403 handlers; HSTS, CSP,
  frame-options, referrer and permissions policies.
- Global `ProblemDetail` error handling with `requestId` and `timestamp`; `DomainException` + `ErrorCategory`.
- Request-ID filter (validated client IDs, MDC); JSON logging; secret masking for console and JSON logs.
- Validated configuration: `JwtProperties` (key directory, active/previous kid),
  `AuthProperties`, `WebSecurityProperties`, `CryptoProperties`; `prod` fail-fast verifier.
- Flyway `V1__baseline`: runtime-role safety checks, schema hardening, explicit grants.
- Postgres role model (`postgres` / `teamboard_owner` / `teamboard_app`) shared by compose and tests.
- Docker: non-root, read-only, capability-free backend image; `docker-compose.yml` and
  `docker-compose.infra.yml` (ports bound to 127.0.0.1).
- `Makefile` with `scripts/*.sh` and `scripts/*.ps1` equivalents; key generation and rotation;
  pre-commit hook.
- GitHub Actions: backend build and nightly OWASP dependency-check.
- Docs: PLAN, ARCHITECTURE, LOCAL_DEVELOPMENT, DATABASE, TESTING, DEPLOYMENT, ADR-0001…0006.

### Security
- Raised `commons-lang3` to 3.21.0 (CVE-2025-48924 in Boot's managed 3.17.0).
