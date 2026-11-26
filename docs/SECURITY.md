# Security

TeamBoard exists to show complete, correct authentication and authorization. This document is
the threat model (STRIDE), shows how each OWASP Top 10 (2021) category is handled, explains how
secrets and keys are managed, and lists the residual risks. To report a vulnerability, see §7.

## 1. Security model in one page

| Concern | Design | Details |
|---------|--------|---------|
| Who is calling | RS256 access tokens (15 min, `sub` + `sid`, **no roles**), rotating opaque refresh tokens in an `HttpOnly; Secure; SameSite=Strict` cookie, TOTP MFA, OAuth (PKCE + one-time code handoff), org-scoped API keys | AUTHENTICATION.md, ADR-0006…0008, 0018, 0019, 0021 |
| What they may do | Role → permission matrix resolved **from the database per request** (Redis-cached, evicted on change); `@RequirePermission` on every org endpoint; policies for "own" rules | AUTHORIZATION.md, ADR-0012, 0013 |
| Whose data | Tenant bound only after the permission check; Hibernate filter + `findByIdAndOrgId` + PostgreSQL RLS under a non-owner role; cross-tenant = 404 | ADR-0012, 0014 |
| Sensitive actions | Sudo mode: every factor re-checked within 10 minutes | ADR-0017, 0020 |
| Operators | Super-admin flag the application cannot write; impersonation ≤ 30 min with a reason, audited per request, closed to security settings | ADR-0022 |
| Accountability | Append-only audit log (grants + trigger), actor from the security context | ADR-0023 |
| Default | Deny by default: a catch-all chain denies unknown routes; ArchUnit fails the build for any endpoint without an authorization decision | ADR-0004 |

## 2. Assets and trust boundaries

**Assets:** account credentials (passwords, TOTP secrets, backup codes), session credentials
(access and refresh tokens, API keys, impersonation tokens), tenant data (orgs, projects, tasks,
comments, members), the audit log, signing and encryption keys, and the super-admin capability.

```mermaid
flowchart LR
    subgraph Internet
      U[Browser]
      M[API client with an API key]
      P[OAuth provider]
    end
    subgraph Edge["Trust boundary 1: the public origin (TLS ingress)"]
      N["nginx: SPA + same-origin proxy (CSP, headers)"]
    end
    subgraph App["Trust boundary 2: the application"]
      B["Backend: filter chains → method security → services → policies"]
    end
    subgraph Data["Trust boundary 3: data stores (private network)"]
      DB[("PostgreSQL: RLS, non-owner role")]
      R[("Redis: deny-list, caches, rate limits")]
      S[SMTP]
    end
    U --> N --> B
    M --> N
    P <-->|PKCE, state, nonce| B
    B --> DB
    B --> R
    B --> S
```

Everything that crosses boundary 1 is untrusted: every body, header, cookie and path parameter.
Boundary 3 must not be reachable from the internet. Compose binds every port to `127.0.0.1`.

## 3. Threat model (STRIDE)

| # | Threat | Where | Mitigation | Verified by |
|---|--------|-------|------------|-------------|
| **S1** | Password guessing / credential stuffing | `/api/auth/login`, re-authentication, OAuth linking | Argon2id; lockout after 5 failures (15 min, counted under a row lock); Bucket4j per-IP and per-account limits with `Retry-After`; identical answers | `LoginIT`, `ReauthenticationIT`, `OAuthAccountLinkingIT` |
| **S2** | Forged or tampered JWT | every API call | RS256 only (no `none`, no HMAC confusion); `kid` from our key ring; `typ: at+jwt`; `iss`/`aud`/`exp`/`sub` validated | `JwtAttackIT` (8 cases) |
| **S3** | Stolen refresh token | refresh cookie | HttpOnly, Secure, SameSite=Strict, path-scoped; rotation with family **reuse detection** revokes the whole session | `RefreshTokenIT` |
| **S4** | Stolen access token used after logout | API | `sid` deny-list in Redis (fail closed), kept for the longest token lifetime | `JwtAttackIT`, `SessionsIT` |
| **S5** | Second-factor bypass | MFA login | Opaque single-use `mfa_pending` token (not a JWT, rejected by the API); TOTP replay protection; shared lockout counter | `MfaLoginIT` |
| **S6** | Login CSRF / code interception in OAuth | `/login/oauth2/**`, `/api/auth/oauth/exchange` | PKCE S256, `state`, `nonce`; request and handoff code bound to the browser by HttpOnly cookies; 60 s single-use code; no tokens in URLs | `OAuthLoginIT` |
| **S7** | Account takeover via a provider email | OAuth | Only provider-verified emails; linking an existing account always needs its password; owner emailed | `OAuthAccountLinkingIT` |
| **S8** | Guessed or leaked API key | `X-API-Key` | 256-bit secret, SHA-256 at rest, constant-time comparison, revocation and expiry; prefix lets a leaked key be identified; key + bearer refused | `ApiKeyIT` |
| **S9** | Impersonation abused or hijacked | admin API | Super-admin from the DB (app cannot grant it), sudo mode + reason, ≤ 30 min, not refreshable, ends with the admin's session, `act` claim validated | `ImpersonationIT`, `ImpersonatorSessionValidatorTest` |
| **T1** | Mass assignment (`role`, `orgId`, `isSuperAdmin`, `createdBy` …) | every request body | Request records list only client fields; unknown JSON properties → 400 | `MassAssignmentIT` (12 endpoints × 8 fields), `SignupIT` |
| **T2** | Lost updates / race conditions | tasks, role changes, transfers, lockout counter | `@Version` optimistic locking; row locks for role rules and failure counts; one-owner partial unique index | `TaskIT`, `OwnershipTransferIT`, `LoginIT` (parallel guesses) |
| **T3** | Tampering with the audit trail | `audit_log` | No UPDATE/DELETE grant; a trigger rejects UPDATE, DELETE and TRUNCATE for every role; `@Immutable` entity; ArchUnit forbids edit methods | `AuditLogIT`, `AuditLogRulesTest` |
| **T4** | CSRF on cookie-authenticated endpoints | refresh, OAuth exchange | Cookie CSRF token + header + `Origin` allow-list; every other API call is bearer-only (no ambient credentials) | `RefreshTokenIT`, `CorsIT` |
| **T5** | XSS / script injection in the SPA | browser | React escaping, no `dangerouslySetInnerHTML`; CSP `script-src 'self'` with no inline scripts or styles; tokens kept out of storage so an injected script finds nothing persisted | nginx config, ESLint, E2E (`security.spec.ts`) |
| **R1** | A user or operator denies an action | everywhere | Audit log of logins (success and failure), logouts, token reuse, MFA, credential changes, role changes, invitations, API keys, impersonation (every request) and every delete; failures survive rollback | `AuditLogIT`, `ImpersonationIT` |
| **I1** | Cross-tenant data access (IDOR) | every org resource | Membership check → 404; `findByIdAndOrgId`; Hibernate filter; **RLS** as the last line, under a role that owns nothing | `TenantIsolationIT`, `AuthorizationMatrixIT` (232 cases), E2E |
| **I2** | User enumeration | signup, login, reset, resend, email change | Identical status and body; response-time floor; email notices instead of errors | `LoginIT`, `SignupIT`, `PasswordResetIT`, `AccountSecurityIT` |
| **I3** | Secrets in logs, URLs or storage | logs, browser | One masker for console and JSON logs; email links use `#fragments`; codes stripped from the URL; tokens never in `localStorage` (ESLint + tests); `Referrer-Policy: no-referrer` | `SensitiveDataMaskerTest`, `tokenStore.test.ts`, E2E |
| **I4** | Secrets at rest | DB | Argon2id passwords; SHA-256 of tokens, codes and keys; AES-256-GCM TOTP secrets | `MfaEnrollmentIT`, `ApiKeyIT` |
| **I5** | Error details leaking internals | API | One `ProblemDetail` handler; no stack traces or exception names; stable codes | `GlobalExceptionHandlerTest` |
| **D1** | Brute force / expensive endpoints flooding the service | auth endpoints | Rate limits (Redis-backed, shared across instances); password length cap before hashing; max page size 100; request header and body limits | `LoginIT`, `RateLimitingTest` |
| **D2** | Redis outage | deny-list, sudo mode | Fail **closed**: tokens rejected, nothing counts as recently authenticated | `RevokedSessionValidatorTest`, `RecentAuthenticationTest` |
| **E1** | Privilege escalation inside an org | role management | `RoleAssignmentPolicy` (no self-change, ADMIN cannot grant ADMIN/OWNER, one OWNER), re-checked on the locked current role | `MemberManagementIT`, `RoleAssignmentPolicyTest` |
| **E2** | Escalation through a stolen access token | account security | Sudo mode (every factor) for password/email change, MFA changes, unlinking, API-key creation, org deletion, transfer, impersonation | `MfaEnrollmentIT`, `AccountSecurityIT`, `OwnershipTransferIT` |
| **E3** | API key exceeding its creator | API keys | Scopes ⊆ creator's permissions, re-intersected with the creator's **current** role per request; non-delegable permissions; no account-level endpoints | `ApiKeyIT`, matrix |
| **E4** | Becoming a super-admin | DB | Column-level grants: the runtime role cannot write `is_super_admin` | `SuperAdminAccessIT` |
| **E5** | Unprotected endpoint added later | code | Deny-by-default chains; ArchUnit requires an authorization annotation on every endpoint, a super-admin check on `/api/admin`, and forbids `@AuthenticationPrincipal` on org endpoints | `ControllerRulesTest` |

## 4. OWASP Top 10 (2021)

| Category | How TeamBoard addresses it |
|----------|----------------------------|
| **A01 Broken Access Control** | Deny-by-default chains and ArchUnit-enforced annotations; permissions from the DB per request; 404 across tenants; RLS under a non-owner role; ownership policies; role-management rules under row locks; sudo mode; impersonation restrictions; matrix of 232 cases + IDOR/RLS attack tests + E2E. |
| **A02 Cryptographic Failures** | TLS required in `prod` (fail-fast verifier); Argon2id (OWASP parameters, upgraded on login); RS256 with RSA-3072 and rotation; AES-256-GCM for TOTP secrets; SHA-256 only for 256-bit random tokens; constant-time comparisons; HSTS at the ingress. |
| **A03 Injection** | JPA with bound parameters only; native queries take parameters; LIKE wildcards escaped in user search; Bean Validation on every request DTO; React escaping and a strict CSP; logs strip CR/LF. |
| **A04 Insecure Design** | A threat model per phase recorded in ADRs; secure defaults for every ambiguity (e.g. ADMIN cannot invite ADMIN, key scopes non-delegable, every MFA factor in sudo mode). |
| **A05 Security Misconfiguration** | `prod` refuses insecure cookies, HTTP, http CORS origins and demo data; Actuator limited to `health`/`info` (+ `metrics` for super-admins); Swagger only in `dev`; security headers on API and SPA; non-root, read-only containers with no capabilities; ports bound to localhost. |
| **A06 Vulnerable and Outdated Components** | OWASP dependency-check in CI (nightly, CVSS ≥ 7 fails); OSV scan of the runtime classpath (§6); `npm audit` gate in CI; patch overrides for Tomcat, Netty, Jackson, Log4j. |
| **A07 Identification and Authentication Failures** | Password policy (12+ characters, 30k common passwords, not the email); lockout + rate limits; rotating refresh tokens with reuse detection; session revocation; MFA with replay protection; verified-email requirements; enumeration-safe answers. |
| **A08 Software and Data Integrity Failures** | Lock files committed and installed with `npm ci --ignore-scripts` in images; Gradle wrapper pinned; signed JWTs; generated API types checked against the backend contract; the audit log cannot be altered. |
| **A09 Security Logging and Monitoring Failures** | `teamboard.security` log stream (warnings for token reuse and lockouts) for a SIEM; persistent audit log including failures; request IDs in every log line and problem response. |
| **A10 Server-Side Request Forgery** | The only outbound calls are to the configured OAuth providers (fixed URLs from configuration, explicit timeouts on the GitHub email call) and SMTP; no user-supplied URLs are fetched; redirects go only to the configured frontend URL. |

## 5. Secrets management and key rotation

| Secret | Where it lives | Rotation |
|--------|----------------|----------|
| JWT signing keys (RSA-3072) | PEM files in `TEAMBOARD_JWT_KEY_DIR`, mounted read-only; never in the image or repo | `make rotate-keys`: new active key; the old public key stays for verification until every token it signed has expired (≤ 60 min) (DEPLOYMENT.md) |
| TOTP encryption key (AES-256) | `TEAMBOARD_MFA_ENCRYPTION_KEY` | The stored format is versioned (`v1:`); rotation needs a re-encryption job (residual risk R5) |
| DB passwords (owner, app), Redis password, SMTP and OAuth client secrets | Environment / secret manager; `.env` locally (gitignored, `.env.example` has dummies) | Rotate in the secret manager, then restart |
| Refresh tokens, email links, invitations, backup codes, API keys | Only SHA-256 hashes in the database | Revocation (logout, reset, revoke); expiry |
| Demo credentials | `application-dev.yml` (public on purpose) | Never active outside `dev`; `prod` refuses to start with them |

No secret is ever logged: `SensitiveDataMasker` covers passwords, tokens, codes, `Authorization`
headers and API keys in both log encoders, and request records mask themselves in `toString()`.

## 6. Dependencies

- **Backend:** OWASP dependency-check runs nightly and on `main` in CI (needs `NVD_API_KEY`),
  failing on CVSS ≥ 7. For Phase 7, the resolved runtime classpath (120 artifacts) was also checked
  against the OSV database:
  - 24 findings were fixed by patch-version overrides in `build.gradle.kts`:
    - Tomcat 10.1.60;
    - Netty 4.1.138;
    - Jackson 2.21.9;
    - Log4j API 2.25.5.
  - Two findings remain, both in Spring Framework 6.2.19, which gets no open-source fix (the fix is
    only in 7.0.9 / Boot 4). Neither applies, so both are suppressed in
    `config/dependency-check-suppressions.xml` with a re-review date:
    - CVE-2026-47890: SSE view fragments; TeamBoard has no SSE and renders no views.
    - CVE-2026-47884: XsltView; not used, and there is no catch-all view mapping.
- **Frontend:** `npm audit` reports 0 vulnerabilities. CI fails on high/critical findings in
  runtime dependencies. React Router 7 and Vitest 4 were chosen because older lines have unpatched
  advisories.

## 7. Reporting a vulnerability

Please report suspected vulnerabilities **privately** to the maintainers (the security contact of
the repository owner). Do not open a public issue. Include the affected version or commit,
reproduction steps and the impact you observed. We aim to acknowledge reports within 3 working
days and to agree a fix and disclosure date within 30 days. Please do not test against systems
you do not own: the Docker setup (`make up`) gives you a complete local instance with demo data.

## 8. Residual risks and what we would do next

| # | Risk | Why it remains / mitigation | Next step |
|---|------|------------------------------|-----------|
| R1 | **Spring Boot 3.5 is past its open-source support window**; two Spring Framework advisories have no 6.2 fix (both not applicable today) | The spec pins Boot 3.x; patch overrides cover Tomcat, Netty, Jackson and Log4j | Migrate to Spring Boot 4 / Framework 7 |
| R2 | No rate limit per API key, and no per-IP limit on failed key attempts | Keys are 256-bit secrets (no brute force); every use is audited | Bucket4j policy per key and per IP for failures |
| R3 | Super-admin MFA is policy, not enforced | Documented in DEPLOYMENT.md | Refuse `@RequireSuperAdmin` unless the admin has MFA enabled |
| R4 | Revoking the super-admin flag does not end running impersonations | Bounded by the 30-minute lifetime; revoking the admin's sessions ends them at once | Check the flag in `ImpersonatorSessionValidator` |
| R5 | The TOTP encryption key cannot be rotated without a re-encryption job | The format is versioned (`v1:`) | Add a `v2` key and a background re-encryption job |
| R6 | Audit writes are synchronous; a failure after commit is only logged | The event is already in the security log | Transactional outbox |
| R7 | No audit retention job | Purge needs an owner-run, trigger-aware procedure (DEPLOYMENT.md) | Scheduled export + purge |
| R8 | Spring's own calls to the OAuth providers use default HTTP timeouts | Only the GitHub email call sets them | Configure the OAuth client `RestClient` timeouts |
| R9 | Impersonation ends in the browser on reload, but the token lives on server-side until expiry | ≤ 30 minutes; ending it explicitly revokes it | `pagehide` beacon to end it |
| R10 | Behind a proxy, rate limits key on the address Tomcat sees | `prod` sets `forward-headers-strategy: native`; the ingress must overwrite `X-Forwarded-For` | Document trusted-proxy configuration per platform |
| R11 | Container images and test-only dependencies are not scanned | Base images are pinned and minimal | Add an image scanner (e.g. Trivy) to CI |
| R12 | No frontend coverage threshold | 25 unit tests + 6 E2E journeys | Re-add coverage once the plugin's dependencies are clean |
