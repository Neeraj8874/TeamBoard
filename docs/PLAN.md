# TeamBoard — Delivery Plan

TeamBoard is a multi-tenant project and task manager whose primary purpose is to
demonstrate complete, correct authentication and authorization with Spring Security 6.
Security is the product; CRUD features exist to give the security model something real
to protect.

## Interpretation

- **Tenant = Organization.** Every tenant-owned row carries `org_id`. Isolation is
  enforced three times: method security (membership resolved from the DB), a
  tenant-scoped data layer (Hibernate filter plus `findByIdAndOrgId`), and PostgreSQL
  Row-Level Security under a non-owner DB role.
- **Roles live in the database, never in tokens.** The access token proves *who* you
  are (`sub`, `sid`); *what* you may do is resolved per request from memberships
  (Redis-cached, evicted on change).
- **Hexagonal inside each feature.** `api` → `application` (use cases and ports) →
  `domain` (pure Java) ← `infrastructure` (adapters). ArchUnit enforces it.
- **Deny by default from the first commit.** Even Phase 0, which has no business
  endpoints, ships a catch-all `denyAll()` filter chain.

## Assumptions (secure defaults; each significant one has an ADR)

| # | Assumption | Where recorded |
|---|------------|----------------|
| A1 | "Spring Boot 3.x latest stable" = **3.5.16** (Boot 4 exists but the spec pins 3.x). springdoc **2.8.x** is the line that supports Boot 3.5. | ADR-0002 |
| A2 | Gradle **9.8.1** wrapper; Java toolchain 21. The Gradle client itself needs JDK 17+, so `JAVA_HOME` must point at JDK 21. | ADR-0002 |
| A3 | Two DB roles: `teamboard_owner` (owns the schema, runs Flyway) and `teamboard_app` (runtime, no ownership, `NOBYPASSRLS`). Grants are explicit per table, with no blanket default privileges. | ADR-0003 |
| A4 | Actuator: only `health` and `info` are public. Every other actuator endpoint is `denyAll` until the super-admin role exists (Phase 5). Swagger UI is served only when `springdoc` is enabled (the `dev` profile). | ADR-0004 |
| A5 | Unit tests (`*Test`) and integration tests (`*IT`) share `src/test/java` and are split into two Gradle tasks by name. `./gradlew build` runs both, so it **requires Docker** (Testcontainers). | ADR-0005 |
| A6 | Problem `type` URIs are URNs (`urn:teamboard:problem:<code>`), so no documentation host is implied. | ADR-0004 |
| A7 | Logs are JSON outside `dev`/`test`. Secrets are masked by one shared `SensitiveDataMasker`, used by both the console and JSON encoders. | ARCHITECTURE.md |
| A8 | Infra ports in docker-compose bind to `127.0.0.1` only. | LOCAL_DEVELOPMENT.md |
| A9 | JWT keys are PEM files in one directory addressed by `kid` (not per-key URLs), so host and container use the same configuration and keys can never be packaged in the artifact. RSA-3072 / RS256. | ADR-0006 |

## Phase checklist

### Phase 0 — Foundation
- [x] `docs/PLAN.md` (this file)
- [x] Repo root: `.gitignore`, `.editorconfig`, `.env.example`, `Makefile`, `README.md`, `CONTRIBUTING.md`, `CHANGELOG.md`
- [x] Gradle (Kotlin DSL) project, Spring Boot 3.5, Java 21 toolchain
- [x] Quality gates in the build: Spotless (google-java-format), Checkstyle, PMD, SpotBugs + find-sec-bugs, JaCoCo, ArchUnit
- [x] Separate `test` (unit) and `integrationTest` (`*IT`, Testcontainers) tasks, both wired into `check`
- [x] Typed, validated `@ConfigurationProperties` (`JwtProperties`, `AuthProperties`, `WebSecurityProperties`, `CryptoProperties`)
- [x] `prod` fail-fast verifier (secure cookie, HTTPS, signing keys, https-only CORS)
- [x] Profiles: `application.yml`, `-dev`, `-test`, `-prod`
- [x] Structured JSON logging (logstash encoder), request-ID in MDC, secret-masking for console and JSON
- [x] Global `ProblemDetail` handler and domain exception base type
- [x] Baseline deny-by-default security: actuator chain, optional API-docs chain, catch-all `denyAll`; ProblemDetail 401/403 handlers; security headers
- [x] Flyway `V1__baseline.sql` (schema hardening and grants to the non-owner app role)
- [x] Docker: `docker-compose.infra.yml` (postgres, redis, mailpit), `docker-compose.yml` (plus backend), backend Dockerfile (non-root)
- [x] `make keys` / `scripts/generate-keys.{sh,ps1}`: RSA JWT keys with `kid` and rotation; MFA AES-256 key
- [x] Script equivalents for all Make targets (`scripts/*.sh`, `scripts/*.ps1`)
- [x] Backend pre-commit hook (Spotless check) via `make hooks`
- [x] ArchUnit skeleton (layering, feature boundaries, annotations, no `System.out`, no field injection)
- [x] Testcontainers base class plus test key material
- [x] GitHub Actions CI (backend build plus coverage, OWASP dependency-check job)
- [x] Docs: `ARCHITECTURE.md` skeleton, `LOCAL_DEVELOPMENT.md`, `DATABASE.md`, `TESTING.md`, `DEPLOYMENT.md`, ADR-0001…0006

### Phase 1 — Core authentication
- [x] `User` aggregate (immutable record), UUIDv7 `IdGenerator`, migration V2 (users, refresh tokens, verification tokens)
- [x] `PasswordHasher` port: Argon2id (OWASP parameters) in `DelegatingPasswordEncoder`, hash upgrade on login; password policy (≥ 12 characters, 30k-entry common-password list, not the email)
- [x] Signup with email verification (Mailpit), no user enumeration, equalised timing (ADR-0010)
- [x] Login via `AuthenticationManager` + `DaoAuthenticationProvider` (lock check after the password check)
- [x] `AccessTokenIssuer` (Nimbus, RS256, `kid`, `typ: at+jwt`, `jti`); `JwtDecoder` over the key ring (active + previous keys)
- [x] Decoder validators: alg, `kid`, typ, iss, aud, exp, sub, revoked `sid` (Redis, fail closed)
- [x] Opaque refresh tokens: hashed, rotation, family reuse detection, `SECURITY_TOKEN_REUSE` event, HttpOnly cookie (ADR-0007)
- [x] Logout, logout-all, sessions list and revoke
- [x] Password reset (30 min, revokes all sessions, lifts lockout)
- [x] Bucket4j + Redis rate limits (per IP via `@RateLimited`, per account in services), `RateLimit-*` / `Retry-After` (ADR-0011)
- [x] Lockout after 5 failures for 15 min, counted under a row lock, owner notified by email
- [x] Filter chains: `/api/auth/**` (CSRF cookie + Origin check), `/api/**` stateless JWT (ADR-0009)
- [x] CORS from `WebSecurityProperties` (credentials only on `/api/auth/**`)
- [x] Async account emails after commit; expired-token purge job
- [x] Tests and docs: `AUTHENTICATION.md`, `API.md`, ADR-0007…0011, attack tests (JWT, reuse, CSRF, enumeration, brute force)

### Phase 2 — Multi-tenancy and RBAC
- [x] Org, Membership, Permission enum (23 permissions), `RolePermissions` matrix
- [x] `@RequirePermission` + `AuthorizationManager<MethodInvocation>`, membership cache in Redis (60 s TTL) with eviction
- [x] `TenantContext`, Hibernate filter, `findByIdAndOrgId`, ArchUnit "no plain findById" (`TenancyRulesTest`)
- [x] RLS policies and transaction-local `set_config('app.current_org_id', …, true)` via `TenantAwareTransactionManager`
- [x] Projects, tasks, comments CRUD; `TaskPolicy`, `CommentPolicy`; optimistic locking on tasks
- [x] `GET /api/orgs/{orgId}/me/permissions`
- [x] Authorization test matrix (120 cases), IDOR tests, RLS bypass tests
- [x] Docs: `AUTHORIZATION.md`, `API.md`, ADR-0012 (404 vs 403), ADR-0013 ("own"), ADR-0014 (filter + RLS)

### Phase 3 — Invitations and role management
- [x] Invitations (72 h, single use, hashed, role ≤ inviter's, email must match verified email); revoke, list, re-invite supersedes; per-inviter rate limit
- [x] Role change and removal rules (one OWNER, no self-change, ADMIN cannot grant ADMIN/OWNER) in `RoleAssignmentPolicy`, re-checked under row locks
- [x] Ownership transfer (re-auth): `@RequiresRecentAuth` + `POST /api/sessions/current/reauthenticate`
- [x] Per-command RLS policies on `memberships`; `invitations` table with RLS; `invitation_org_id` function
- [x] Tests (matrix now 150 cases) and docs: ADR-0015 (role rules), ADR-0016 (acceptance across tenants), ADR-0017 (sudo mode)

### Phase 4 — Advanced authentication
- [x] OAuth2 login (Google, GitHub) with PKCE; one-time 60 s code handoff bound to the browser; explicit account linking
- [x] `OAuthUserInfoExtractor` per provider (Google OIDC, GitHub with verified primary email)
- [x] TOTP MFA: enroll, confirm, 10 hashed backup codes, `mfa_pending` token, replay protection
- [x] AES-256-GCM `AttributeConverter` for MFA secrets
- [x] `@RequiresRecentAuth` with every factor (password + code), applied to all sensitive actions; org deletion
- [x] Change password and change email flows
- [x] Tests (fake OAuth provider, MFA, account security, org deletion) and docs: ADR-0018 (OAuth handoff), ADR-0019 (TOTP MFA), ADR-0020 (credential changes and sudo scope)

### Phase 5 — Machine and admin access
- [x] Migration V6: `api_keys` (RLS + `api_key_org_id` definer lookup), append-only `audit_log` (RLS, trigger, `SELECT, INSERT` only), `users.is_super_admin` (not writable by the app role)
- [x] API keys (`tb_live_<prefix>_<secret>`, SHA-256, scopes ⊆ creator permissions, non-delegable scopes, expiry, revoke, sudo mode to create)
- [x] `ApiKeyAuthenticationFilter` (`X-API-Key`) + `ApiKeyAuthenticationProvider` in the `/api/**` chain; keys go through the same `@RequirePermission` check (creator's role ∩ scopes)
- [x] `@RequireUser` replaces `isAuthenticated()` on account-level endpoints (API keys refused)
- [x] Audit log via `SecurityEvent`s (moved to `common.audit`); `@TransactionalEventListener` → `REQUIRES_NEW` writer; failures recorded on rollback; every delete audited; org and platform read APIs
- [x] Super-admin (`@RequireSuperAdmin`, DB flag), user list, impersonation (`act` claim, ≤ 30 min, reason, sudo mode, `@NotWhileImpersonating` on security settings, every request audited, ends with the admin's session)
- [x] Actuator: `metrics` exposed for super-admins; `health`/`info` public
- [x] Tests (`ApiKeyIT`, `AuditLogIT`, `ImpersonationIT`, `SuperAdminAccessIT`, matrix 232 cases with API-key callers, unit tests, ArchUnit rules) and docs: ADR-0021 (API keys), ADR-0022 (super-admin + impersonation), ADR-0023 (audit log)

### Phase 6 — Frontend
- [x] Vite + React 18 + TS strict, Tailwind, TanStack Query, RHF + zod, OpenAPI types (`openapi-typescript`, snapshot guarded by `OpenApiContractIT` and `npm run check:api`)
- [x] In-memory token store, silent refresh (start-up, timer, 401), single-flight 401 interceptor; impersonation token never refreshed
- [x] All pages listed in the spec; `<Can>` and `usePermission`; sudo-mode dialog (`useSudo`); impersonation banner
- [x] ESLint (strict type-checked + react-hooks + jsx-a11y strict + `import/no-restricted-paths` + no browser storage), Prettier, Husky + lint-staged (one hook for backend and frontend)
- [x] Vitest + RTL + MSW tests; nginx image (CSP, same-origin proxy); compose `frontend` service; CI frontend job; `make frontend`

### Phase 7 — Hardening and docs
- [x] Full attack test catalogue (every item of the spec's list, plus `MassAssignmentIT` across all body endpoints); Playwright E2E with the Mailpit API (`make e2e`, CI `e2e` job)
- [x] JaCoCo ≥ 85 % gate verified on `auth`, `security`, `membership`, `apikey` (plus `invitation`, `audit`, `admin`)
- [x] Dependency check: runtime classpath scanned against OSV, 24 findings fixed by patch overrides, 2 non-applicable Spring advisories suppressed with reasons; `npm audit` 0; `SECURITY.md` (STRIDE, OWASP Top 10, secrets, key rotation, reporting, residual risks)
- [x] Seed data (two orgs, every role, one MFA user with a documented TOTP seed, a super-admin, projects/tasks/comments; dev profile only, idempotent, `make seed`), demo script (`make demo`, 20 self-checking steps) and `docs/DEMO.md`
- [x] Final review of every doc; self-review of residual risks (below and SECURITY.md §8)

## Deviations log

| Phase | Deviation | Reason |
|-------|-----------|--------|
| 0 | The frontend service, Husky and lint-staged are not in Phase 0. | They depend on the frontend project created in Phase 6. The backend pre-commit hook ships now (`make hooks`). |
| 0 | `docker-compose.yml` has no `frontend` service yet. | Added in Phase 6 together with the nginx image. |
| 0 | The Make targets `frontend`, `seed` and `e2e` are not defined yet. | Defining them before the frontend, seed data and Playwright suite exist would be placeholder code. They land in Phases 6 and 7. Extra targets added: `rotate-keys`, `build`, `hooks`. |
| 0 | `config/` holds `checkstyle.xml` plus `checkstyle-suppressions.xml` and `dependency-check-suppressions.xml`. | Suppressions are kept separate and justified line by line. |
| 0 | The Phase 0 security baseline already includes the ProblemDetail 401/403 handlers and security headers (listed under Phase 1 in the spec). | Deny-by-default needs consistent error responses from day one. |
| 1 | `SECURITY_TOKEN_REUSE` (and the other security events) go to the `teamboard.security` log, not an audit table. | The audit log is Phase 5. The events are already published; Phase 5 adds a persistent `@TransactionalEventListener` without touching the publishers. |
| 1 | No separate `AccessTokenVerifier` port. | Verification *is* the resource server's `JwtDecoder` (`JwtConfig`). A second interface would have no caller. The Phase 4 `mfa_pending` token will get its own decoder. |
| 1 | No `BaseEntity` superclass. | Phase 1 has no tenant-owned entities; the three entities share nothing but an id. `TenantScopedEntity` arrives with the first tenant table (Phase 2). |
| 1 | Domain types are immutable records, mapped by hand to JPA entities in `infrastructure`; MapStruct maps application read models to API responses. | MapStruct cannot map `Optional`-returning accessors, which the "no null from public methods" rule requires on the domain. The hand-written adapters are small and tested through the ITs. |
| 1 | Logout is `DELETE /api/sessions/current` (bearer-authenticated), not an `/api/auth/logout` cookie endpoint. | The refresh cookie is scoped to `/api/auth/refresh` (spec), so it never reaches a logout URL. The access token identifies the session (`sid`); the response still deletes the cookie. |
| 1 | Additions: `max-session-lifetime` (30 days absolute cap), `jti` and `typ: at+jwt` in access tokens, `session_started_at` column, unknown JSON properties rejected (400). | Each closes a gap: endless sliding sessions, indistinguishable tokens, token-type confusion, silent mass assignment. Recorded in ADR-0007/0008 and AUTHENTICATION.md. |
| 1 | A password reset also verifies the email address and lifts any lockout. | Following the emailed link proves mailbox control; leaving the account locked would let an attacker keep a victim out indefinitely. |
| 2 | `TenantContext` is bound by the permission check (`PermissionAuthorizationManager`), not by a separate servlet filter; a cleanup filter clears it. | A filter runs before authorization and cannot know whether the caller is a member; binding a tenant for a non-member would be backwards. "Set after authorization" is exactly what the spec asks. |
| 2 | The Hibernate filter and RLS settings are applied per **transaction** (`TenantAwareTransactionManager`), not per request. | Transaction-local `set_config` cannot leak across pooled connections, and the hook covers every way a transaction starts. |
| 2 | No `DELETE /api/orgs/{orgId}` yet. | The spec requires re-authentication for org deletion. `@RequiresRecentAuth` now exists (Phase 3), but org deletion stays in Phase 4 with the other sudo-mode actions. |
| 2 | Added `ORG_TRANSFER_OWNERSHIP` to the catalogue. | The spec grants ownership transfer to OWNER only but lists no constant for it. |
| 2 | `memberships` has a surrogate `id` (unique `(org_id, user_id)`). | Lets it extend `TenantScopedEntity` like every tenant entity. |
| 2 | "Own" task = creator or assignee for update, creator only for delete; comments are not editable. | The spec does not define "own" (ADR-0013), and has no comment-update permission. |
| 2 | An invalid request body answers 400 even for a non-member (before the 404 membership check). | Spring binds and validates arguments before method security runs. The 400 is identical for every org id, so nothing is revealed. |
| 3 | `@RequiresRecentAuth` and `POST /api/sessions/current/reauthenticate` ship in Phase 3, not 4 (password only; Phase 4 adds TOTP). | The spec requires re-authentication for ownership transfer, which is Phase 3 scope (ADR-0017). |
| 3 | An ADMIN cannot invite an ADMIN, although the spec says "a role no higher than their own". | The spec also forbids an ADMIN from promoting anyone to ADMIN; an invitation would be the same promotion. The more restrictive reading wins (ADR-0015). |
| 3 | OWNER is never invitable or assignable; after a transfer the previous owner becomes ADMIN. | Exactly one OWNER at all times; ownership moves only through the re-authenticated transfer (ADR-0015). |
| 3 | No "leave organization" endpoint; nobody can remove themselves. | Not in the spec, and self-removal would conflict with "nobody changes their own role" and the one-OWNER rule. |
| 3 | An ADMIN cannot revoke an ADMIN invitation sent by the OWNER. | Revocation follows the same assignment rule as inviting (ADR-0015). |
| 3 | Invitation acceptance uses a `SECURITY DEFINER` function to map a token hash to its org. | The invitee is not a member, so RLS hides the row; the function exposes only the org id, only for the exact hash (ADR-0016). |
| 3 | Re-authentication failures answer `403 reauthentication-failed`, not `401`. | The session is valid; a 401 would trigger the SPA's refresh path. Wrong passwords still count towards the lockout. |
| 3 | Role changes, removals, invitations and transfers are `SecurityEvent`s in the security log, not yet the audit table. | The audit log is Phase 5 (same as Phase 1's events). |
| 3 | The coverage gate also covers `invitation*`. | Invitations grant memberships, so they are as security-critical as the packages the spec names. |
| 3 | Fixed a Phase 2 gap: `MembershipRegistry.addMember` cached the new role **before** commit. | A rolled-back insert could have left a cached grant for up to 60 s. Every membership write now evicts immediately and again after the transaction completes. |
| 4 | TOTP is implemented in the domain (`Totp`, RFC 6238), not with `dev.samstevens.totp`. | The library has had no release since 2020; the algorithm is ~40 lines, pinned to the RFC test vectors (ADR-0019). |
| 4 | The QR code is drawn by the SPA from the returned `otpauth://` URI; the API returns no image. | Keeps the secret off third-party services and out of image libraries (ADR-0019). |
| 4 | The `mfa_pending` token is an opaque Redis-backed secret, not a JWT with its own decoder (Phase 1 note). | Single use and revocation come for free, and the resource server can never mistake it for an access token (ADR-0019). |
| 4 | Re-authentication requires every factor the account has (password **and** code with MFA). | "Password/MFA check" is ambiguous; the stricter reading matches sign-in (ADR-0020). |
| 4 | Sudo mode also guards MFA enrollment, backup-code regeneration and OAuth unlinking. | Same threat as disabling MFA: a stolen access token must not change how the account authenticates (ADR-0020). |
| 4 | Password change needs no "current password" field; enabling MFA and changing the password end the other sessions. | Sudo mode already proved the credentials; other sessions were established with the old credentials (ADR-0019/0020). |
| 4 | OAuth requires a provider-verified email to create or link an account; OAuth-only accounts must set a password before linking a second provider. | Unverified addresses would allow takeover or squatting; linking needs a password by spec (ADR-0018). |
| 4 | The pending OAuth authorization request is stored in Redis bound to a cookie, not in an HTTP session; provider tokens are discarded. | The API stays sessionless and horizontally scalable; nothing is kept that is never used (ADR-0018). |
| 4 | Org deletion is a hard delete (cascade). | Nothing of the tenant remains to leak; the Phase 5 audit log keeps the record (ADR-0020). |
| 4 | `OrganizationDeletionIT` covers deletion per caller type instead of the matrix. | A successful case would delete the org every later case needs (same as ownership transfer). |
| 4 | Email-change notices are sent to the old address on completion; a taken new address gets a notice instead of a link. | Spec notice plus no enumeration (ADR-0020). |
| 5 | API keys are sent in `X-API-Key`, not `Authorization: Bearer`; a request with both is 401. | The spec names no header. A separate header can never be mistaken for a JWT, and ambiguous double credentials are refused (ADR-0021). |
| 5 | A key acts as its creator: effective permissions = scopes ∩ the creator's *current* role; removing the creator kills the key. | "Scopes take the place of a role" leaves open what happens when the creator changes. Re-checking per request means a key can never outrank its maker (ADR-0021). |
| 5 | `apikey:manage`, `org:delete` and `org:transfer-ownership` can never be key scopes. | A key must not mint keys or destroy/give away the org; those actions also need sudo mode, which a key cannot pass (ADR-0021). |
| 5 | `@RequireUser` (a `@PreAuthorize` meta-annotation) replaces `@PreAuthorize("isAuthenticated()")`. | An API key is authenticated too; account-level endpoints must refuse it (403). ArchUnit accepts meta-annotations. |
| 5 | Fixed a latent bug: `ProjectController.create` read the caller from `@AuthenticationPrincipal`. It now uses `CurrentActor`, and ArchUnit forbids the pattern on `@RequirePermission` methods. | The principal is not a user for API keys (500 found by `ApiKeyIT`). |
| 5 | `SecurityEvent` moved from `auth.application` to the shared kernel (`common.audit`) and gained `audit*` default methods. Project, task and comment deletes now publish events; task deletion moved to `TaskDeletionService`. | Every feature publishes security events; the audit log needs org, target and metadata from each. "All deletes" must be audited. The extraction keeps `TaskService` within the 6-parameter limit. |
| 5 | The audit actor comes from the security context (user, API key, impersonator), not from the event. | A publisher cannot forget or forge it, and `impersonator_id` lands on every entry during an impersonation (ADR-0023). |
| 5 | The audit log is append-only for the owner role too (trigger), and `org_id` has no FK. | Defence beyond grants; the record of a deleted org must survive it (ADR-0023). |
| 5 | Added `GET /api/admin/audit-log` (super-admin; platform entries or one org's, incl. deleted orgs). | Account-level events (logins, impersonations) have no org, so no org admin could ever see them. |
| 5 | `users.is_super_admin` cannot be written by the runtime role (column-level grants); a DBA grants it. | No application bug or mass-assignment can create a super-admin (ADR-0022). |
| 5 | Impersonation: sudo mode to start; never oneself or another super-admin; not refreshable; ends with the super-admin's own session; `GET/DELETE /api/impersonation/current` for the banner and early exit. | Secure defaults for what the spec leaves open (ADR-0022). |
| 5 | Security settings are closed to impersonators by a deny-list annotation (`@NotWhileImpersonating`) plus every sudo-mode endpoint; invitation acceptance and API keys count as security settings. | Matches the spec's wording; the endpoint checklist requires the annotation on new security endpoints (ADR-0022). |
| 5 | Every request made with an impersonation token is audited (`IMPERSONATED_REQUEST`), reads included. | "Every action audit-logged": reading a user's data as them is an action worth recording. |
| 5 | The revoked-session deny-list keeps entries 60 minutes (max token lifetime), not the access-token TTL. | An ended impersonation (up to 30 minutes) must not become valid again when its deny-list entry expires. |
| 5 | Actuator exposes `metrics` (super-admin) besides `health`/`info`; nothing else. | The spec requires super-admin for non-public endpoints; `env`, `heapdump` and the like are too risky to expose at all. |
| 6 | React Router **7** (not 6) and Vitest **4**; Node **20.11+** is enforced by the scripts. | Every React Router 6 release has unpatched advisories (open redirect, fixed only in 7.18) and Vitest < 4.1.12 has two; both fixes need Node 20, which the spec names anyway. `npm audit` reports 0 vulnerabilities. |
| 6 | The SPA and API share one origin: Vite (dev) and nginx (Docker) proxy `/api`, `/oauth2`, `/login/oauth2`. OAuth callback URLs are now `http://localhost:5173/login/oauth2/code/{provider}` (was `:8080`). | The `SameSite=Strict` refresh cookie and the OAuth handoff cookie must be first-party to the SPA; no CORS-with-credentials is needed (ADR-0024). |
| 6 | Added `superAdmin` to `GET /api/users/me`. | The SPA must know whether to show the admin area; the server still checks the flag on every admin request. |
| 6 | The OpenAPI document is now precise: server-filled arguments hidden, `Pageable`/query records flattened, response fields required, `@Nullable` fields typed `T \| null`. `OpenApiContractIT` fails when `frontend/openapi/openapi.json` is stale. | "API types generated from the OpenAPI spec" is only useful when the spec is exact and current. |
| 6 | The roles overview page describes each role in words and lists the caller's real permissions from the server. | There is no endpoint for the whole matrix; the descriptive table states that the server's `RolePermissions` is authoritative. |
| 6 | The pre-commit hook moved to Husky (`frontend/.husky/pre-commit`), which calls the existing backend Spotless check and then lint-staged. | One hook for the whole repository; `make hooks` installs it (needs Node 20). |
| 6 | No frontend coverage threshold. | `@vitest/coverage-v8` pulled in vulnerable dependencies at the time; the spec gates coverage on backend packages only. E2E follows in Phase 7. |
| 7 | Demo data comes from a `dev`-profile `ApplicationRunner` (one of the spec's two options), not a Flyway `R__` script; it runs on every dev start-up and is idempotent. `make seed` restarts the backend. | Password hashes (Argon2) and the TOTP secret (AES-GCM with the deployment's key) cannot be precomputed in SQL; the seeder uses the real domain and use cases. `prod` refuses `teamboard.seed.enabled=true`. |
| 7 | The seeder grants the demo super-admin with the schema owner's (Flyway) credentials. | The runtime role cannot write `is_super_admin` (V6); the seeder does what the DBA procedure does. |
| 7 | Dependency check: the OWASP plugin needs an NVD API key (CI secret), so the Phase 7 check used the OSV database for the resolved runtime classpath; Tomcat, Netty, Jackson and Log4j are overridden to patched versions. Two Spring Framework 6.2 advisories have no open-source fix and do not apply (no SSE views, no XsltView); suppressed until 2027-03-31. | A clean, evidence-based result without a local NVD mirror; the nightly CI job still runs dependency-check. |
| 7 | A deliberate sign-out no longer remembers the page for the next sign-in (found by the E2E suite). | Otherwise the next person to sign in on that browser would land on the previous user's last page. A lost session still returns to the page. |
| 7 | `make e2e` clears the per-IP rate-limit buckets before running. | Behind nginx every request comes from one address; repeated local runs would otherwise exhaust the signup limit (10/hour). |
| 1 | User deletion (`deleted_at`) has no use case yet; a deleted user's open sessions would survive until expiry. | No deletion endpoint exists in Phase 1. Whatever phase adds deletion must call `SessionRevoker.revokeAllSessions` in the same transaction. |

## Final self-review

**Definition of done:**

- [x] `docker compose up` (`make up`) starts everything and seeds the demo data.
- [x] The README steps work on a clean machine (`cp .env.example .env`, `make keys`, `make up`).
- [x] `./gradlew build` passes every unit, integration and ArchUnit test plus the coverage gate.
- [x] E2E passes against the stack, and CI runs it.
- [x] Every endpoint is in docs/API.md and covered by the authorization matrix or a dedicated IT.
- [x] No secrets are in the repository, and `.env.example` is complete.

**What went well:**

- Authorization is decided in one place per concern:
  - the permission check (users and API keys alike);
  - policies;
  - role rules;
  - sudo mode;
  - impersonation limits.
- Each of these is enforced again in the database where possible: RLS, column grants, the
  append-only trigger and the one-owner index.
- Architecture rules (ArchUnit, ESLint) make the most dangerous mistakes fail the build: an
  unannotated endpoint, a cross-feature import, a token in browser storage, an org endpoint that
  reads the caller from the principal.
- The E2E suite and the API key work each caught a real bug (the sign-out return path; the 500 for
  API keys on project creation).

**Residual risks:** see [SECURITY.md §8](SECURITY.md#8-residual-risks-and-what-we-would-do-next).
The most important:

1. **Spring Boot 3.5 has left open-source support.** Migrate to Boot 4.
2. **No per-API-key rate limit.**
3. **MFA for super-admins** is policy, not enforced.
4. **No key rotation for the TOTP encryption key.**
5. **Audit writes are synchronous and not outboxed.**

**With more time:**

- Introduce service accounts, so API keys don't depend on a person's membership.
- Add WebAuthn as a second factor.
- Move the audit log to an outbox, with export to a SIEM.
- Add rate limits per API key and per tenant.
- Scan container images in CI.
- Add a frontend coverage gate and visual regression tests.
- Add Testcontainers-based contract tests for the nginx configuration (CSP, proxying).
