# Architecture

> Status: **complete (Phase 7).** Everything here describes code that exists. Security
> properties and residual risks: [SECURITY.md](SECURITY.md).

## 1. System context (C4 level 1)

```mermaid
C4Context
  title TeamBoard: system context
  Person(member, "Org member", "Owner, admin, member or viewer of one or more orgs")
  Person(superAdmin, "Platform super-admin", "Operates the platform, can impersonate")
  System_Ext(script, "Automation / CI", "Calls the API with an org-scoped API key")
  System(teamboard, "TeamBoard", "Multi-tenant project and task manager")
  System_Ext(idp, "Google / GitHub", "OAuth2 / OIDC identity providers")
  System_Ext(smtp, "SMTP relay", "Mailpit locally")

  Rel(member, teamboard, "Uses", "HTTPS, browser SPA")
  Rel(superAdmin, teamboard, "Administers", "HTTPS")
  Rel(script, teamboard, "Calls API", "HTTPS + API key")
  Rel(teamboard, idp, "OAuth2 code flow + PKCE")
  Rel(teamboard, smtp, "Verification, reset and notice emails", "SMTP")
```

## 2. Containers (C4 level 2)

```mermaid
C4Container
  title TeamBoard: containers
  Person(user, "User")
  System_Boundary(tb, "TeamBoard") {
    Container(spa, "Web SPA", "React 18, Vite, TypeScript; served by nginx", "Access token in memory only; nginx proxies /api, /oauth2, /login/oauth2 (one origin)")
    Container(api, "Backend API", "Java 21, Spring Boot 3.5, Spring Security 6", "Authentication, authorization, business logic")
    ContainerDb(pg, "PostgreSQL 16", "Relational DB", "Tenant data, protected by Row-Level Security")
    ContainerDb(redis, "Redis 7", "Key-value", "Session revocation, permission cache, rate limits, lockout counters")
  }
  System_Ext(mail, "SMTP / Mailpit")

  Rel(user, spa, "Uses", "HTTPS")
  Rel(spa, api, "JSON over HTTPS, same origin via the proxy", "Bearer JWT + HttpOnly refresh cookie (+ CSRF)")
  Rel(api, pg, "JDBC as teamboard_app (non-owner)")
  Rel(api, redis, "RESP (password auth)")
  Rel(api, mail, "SMTP")
```

## 3. Code organisation

**Package by feature, then by layer inside the feature** (ADR-0001). Searching for a
feature name finds all of its code. Predictable suffixes (`*Controller`, `*Service`,
`*Policy`, `*Properties`, …) make filename searches reliable.

```
com.teamboard
├── common/            shared kernel: no feature dependencies (ArchUnit-enforced)
│   ├── api/           GlobalExceptionHandler, ProblemDetailFactory, PageResponse
│   ├── audit/         SecurityEvent (every auditable fact), AuditTarget
│   ├── async/         @EnableAsync / @EnableScheduling, async failure logging
│   ├── crypto/        SecureTokenGenerator, TokenHashing (SHA-256), CryptoProperties
│   ├── domain/        DomainException, RetryLaterException, ErrorCategory (pure Java)
│   ├── persistence/   TenantScopedEntity (+ Hibernate filter), TenantAwareTransactionManager
│   ├── tenant/        TenantContext (org bound to the request after authorization)
│   ├── id/            IdGenerator port, UuidV7Generator
│   ├── logging/       SensitiveDataMasker + Logback/logstash masking adapters
│   ├── time/          the single UTC Clock bean
│   └── web/           RequestIdFilter, ClientContext (IP + user agent) argument resolver
├── security/          cross-cutting web security
│   ├── config/        filter chains (auth, API, actuator, docs, catch-all), CORS,
│   │                  OriginVerificationFilter, headers, 401/403 handlers, prod verifier
│   ├── jwt/           JwtProperties, JwtKeyRing, JwtConfig (encoder/decoder + validators),
│   │                  RevokedSessionValidator, AccessTokenAuthenticationConverter
│   │                  ImpersonatorSessionValidator (act claim)
│   ├── apikey/        ApiKeyAuthenticationFilter (X-API-Key) + ApiKeyAuthenticationProvider
│   ├── authentication/ AuthenticatedUser / ApiKeyPrincipal and their tokens, audit caller
│   │                  from the security context, ImpersonationAuditFilter
│   ├── authorization/ @RequirePermission + PermissionAuthorizationManager, CurrentActor,
│   │                  @RequireUser, @RequireSuperAdmin, @NotWhileImpersonating,
│   │                  @RequiresRecentAuth, @PublicEndpoint, OrgContextCleanupFilter
│   └── ratelimit/     @RateLimited, RateLimitInterceptor, Bucket4j/Redis RateLimiter
├── user/              the User aggregate
│   ├── api/           UserController (GET /api/users/me)
│   ├── application/   UserRepository port, UserProfileService,
│   │                  UserDirectory (super-admin flag, user search)
│   ├── domain/        User, EmailAddress, LockoutPolicy
│   └── infrastructure/ UserEntity, JPA adapter
├── auth/              signup, login, tokens, sessions, email links, password reset
│   ├── api/           controllers, request/response records, TokenResponses (cookies)
│   ├── application/   *Service use cases, ports (AccessTokenIssuer, RefreshTokenStore,
│   │                  VerificationTokenStore, RevokedSessions, PasswordHasher,
│   │                  RecentAuthentications), sudo mode (RecentAuthentication), events
│   ├── domain/        PasswordPolicy, RefreshToken, VerificationToken, exceptions
│   └── infrastructure/ JPA stores, Argon2, UserDetailsService, Nimbus issuer,
│                      Redis deny-list, security-event logger
├── membership/        Role, Permission catalogue, RolePermissions matrix, Actor,
│                      RoleAssignmentPolicy; MembershipLookup (Redis-cached),
│                      MembershipRegistry (every write + cache eviction),
│                      members list, role changes, removal
├── invitation/        invite, list, revoke, accept (token → org via invitation_org_id)
├── org/               organizations (tenants): create, list mine, read, rename, my permissions,
│                      ownership transfer (@RequiresRecentAuth)
├── project/           projects CRUD                       ┐ tenant-owned: TenantScopedEntity,
├── task/              tasks CRUD + TaskPolicy, @Version   │ findByIdAndOrgId only,
├── comment/           comments + CommentPolicy            ┘ RLS
├── apikey/            org-scoped API keys: create (sudo), list, revoke; ApiKeyAuthenticator
│                      (prefix → org via api_key_org_id, then constant-time hash match)
├── audit/             AuditEventListener → AuditLogWriter (REQUIRES_NEW), append-only
│                      AuditRecorder, org and platform audit-log queries
├── admin/             super-admin user list, impersonation (act-claim tokens, 30 min)
└── notification/      account emails
    ├── application/   MailSender port, templates, AccountMailListener (async, after commit)
    └── infrastructure/ SmtpMailSender
```

### Dependency rules (enforced by `architecture/*Test`)

| Rule | Test |
|------|------|
| `domain` imports no Spring, JPA, Jackson, servlet, or other layer | `LayeredArchitectureTest.domainIsFreeOfFrameworks` |
| `application` does not depend on `api`, `infrastructure`, Spring Web or Redis | `applicationDoesNotDependOnAdapters` |
| `api` does not depend on `infrastructure` | `apiDoesNotReachIntoInfrastructure` |
| `common` depends on no feature | `sharedKernelDoesNotDependOnFeatures` |
| A feature reaches another feature only via its `application`/`domain` layer | `featuresCollaborateOnlyThroughApplicationLayer` |
| Every public `@RestController` method has `@RequirePermission`, `@PreAuthorize` or `@PublicEndpoint` | `ControllerRulesTest.everyEndpointDeclaresItsAuthorization` |
| `@RequiresRecentAuth` sits next to a real authorization annotation, never `@PublicEndpoint` | `ControllerRulesTest.recentAuthenticationIsAlwaysOnTopOfARealCheck` |
| Every `@RequirePermission` method has a `UUID orgId` parameter | `TenancyRulesTest.permissionChecksNameTheOrg` |
| Tenant entities extend `TenantScopedEntity`; tenant repositories/ports expose no `findById` and no `CrudRepository` | `TenancyRulesTest` |
| Controllers never touch repositories; `api` never sees `@Entity` types | `ControllerRulesTest` |
| `@Transactional` only in `application`; Spring's annotation only | `CodingRulesTest` |
| No `System.out`, JUL, field injection, or generic exceptions | `CodingRulesTest` |

## 4. Spring Security filter chains

Several `SecurityFilterChain` beans, each with its own `securityMatcher`, are evaluated in
`@Order`. The first match handles the request, and the catch-all denies everything else.

```mermaid
flowchart TD
    R([HTTP request]) --> RID[RequestIdFilter<br/>HIGHEST_PRECEDENCE<br/>X-Request-Id → MDC]
    RID --> FCP{FilterChainProxy<br/>first matching chain}
    FCP -->|"/api/auth/**" · order 10| C1["Auth chain ✅<br/>CORS (credentials) → Origin check → CSRF (refresh only)<br/>listed POSTs + GET csrf: permitAll<br/>everything else: denyAll"]
    FCP -->|"/api/**" · order 20| C2["API chain ✅<br/>CORS (no credentials) → API-key filter (X-API-Key)<br/>→ Bearer JWT resource server (+ act validation)<br/>authenticated + method security<br/>→ impersonation audit filter"]
    FCP -->|"/oauth2/**, /login/oauth2/**" · order 30| C3["OAuth login chain ✅<br/>per-IP rate limit → oauth2Login (PKCE, state, nonce)<br/>request bound to browser, stored in Redis<br/>success → one-time code handoff to the SPA<br/>(denyAll when no provider is configured)"]
    FCP -->|"actuator endpoints" · order 40| C4["Actuator chain ✅<br/>health, info: permitAll<br/>metrics: Bearer JWT + super-admin (DB)"]
    FCP -->|"/v3/api-docs, /swagger-ui" · order 50<br/>only if springdoc enabled| C5["API-docs chain ✅<br/>GET permitAll, else denyAll"]
    FCP -->|anything else · LOWEST| C6["Catch-all chain ✅<br/>denyAll"]
    C1 & C2 & C3 & C4 & C5 & C6 --> EH["ProblemDetail 401 / 403<br/>(entry point / access-denied handler)"]
    C1 & C2 --> MVC["DispatcherServlet<br/>RateLimitInterceptor (@RateLimited)<br/>@RequireUser / @RequirePermission / @RequireSuperAdmin / @PublicEndpoint<br/>then @NotWhileImpersonating, @RequiresRecentAuth"]
```

JWT validation in the API chain: RS256 only → key by `kid` → `typ: at+jwt` → `exp` / `iss` /
`aud` / `sub` → `sid` not revoked (Redis, fail closed) → for impersonation tokens, a valid
`act` claim whose super-admin session is not revoked. API keys are verified by
`ApiKeyAuthenticationFilter` before the bearer filter; a request carrying both credentials is
rejected (ADR-0021). Details and diagrams of every
authentication flow are in [AUTHENTICATION.md](AUTHENTICATION.md); the CSRF design is in
ADR-0009.

Every chain applies the same `SecurityHeadersPolicy`: HSTS (1 year, subdomains), a CSP
(`default-src 'none'` for JSON), `X-Content-Type-Options: nosniff`,
`X-Frame-Options: DENY`, `Referrer-Policy: no-referrer` and a restrictive
`Permissions-Policy`. Every chain shares `StatelessChainDefaults`: no session, no form login
or HTTP Basic, no HTTP session (the OAuth chain keeps its pending request in Redis, ADR-0018).
CSRF is disabled on every chain except the auth chain, *only* because no cookie authenticates
there. The OAuth chain's GET redirects change no state; its callback is protected by `state`
plus the browser-bound request cookie.

## 5. Request lifecycle (target design)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant F as Filter chain
    participant T as TenantContext filter
    participant M as Method security
    participant S as Application service
    participant P as Policy
    participant R as Tenant-scoped repository
    participant DB as PostgreSQL (RLS)
    C->>F: GET /api/orgs/{orgId}/tasks/{id}<br/>Authorization: Bearer …
    F->>F: Verify JWT (alg, kid, iss, aud, exp)<br/>+ session not revoked (Redis)
    F->>T: authenticated principal
    T->>T: bind orgId for this request
    T->>M: @RequirePermission(TASK_READ)
    M->>M: membership(user, org) from DB<br/>(Redis-cached) → role → permissions
    M->>S: allowed
    S->>P: ownership / attribute rules (*_OWN)
    S->>R: findByIdAndOrgId(id, orgId)
    R->>DB: SET LOCAL app.current_org_id = orgId<br/>SELECT … (Hibernate filter + RLS)
    DB-->>R: row, or nothing if cross-tenant
    R-->>S: Optional.empty() → TaskNotFoundException → 404
```

Every step exists as of Phase 3. Since Phase 5, step 2 also verifies API keys, and the
permission check resolves a key as its creator's role narrowed to the key's scopes. Sensitive endpoints add a
`@RequiresRecentAuth` check right after the permission check. Note that the tenant is
bound by the permission check itself, not by a separate filter: binding it before
membership is verified would hand an unauthorized caller a tenant context. Details:
[AUTHORIZATION.md](AUTHORIZATION.md), ADR-0012/0013/0014.

## 6. Cross-cutting concerns

| Concern | Implementation |
|---------|----------------|
| Errors | One `@RestControllerAdvice` (`GlobalExceptionHandler`). Domain exceptions map by `ErrorCategory`. Unexpected errors become a generic 500 that carries a `requestId`; stack traces are never sent to clients. Security exceptions are re-thrown so the filter chain answers 401/403. |
| Problem format | RFC 7807 `application/problem+json`; `type` = `urn:teamboard:problem:<code>`, plus `timestamp` and `requestId`. |
| Logging | `dev`/`test`: readable console lines. Elsewhere: JSON (logstash encoder) with `requestId`. Secrets are masked by `SensitiveDataMasker` in both paths (JWTs, `Bearer …`, `tb_live_…` keys, `password=`, `?code=`, …). |
| Configuration | Typed, validated `@ConfigurationProperties` records; a missing or malformed secret stops startup. `ProductionReadinessVerifier` refuses insecure `prod` settings. |
| Time | One UTC `Clock` bean. |
| Identifiers | UUIDv7 from the `IdGenerator` port: time-ordered for index locality, random bits from `SecureRandom`. |
| Events | Application services publish records (`LoginSucceededEvent`, `RefreshTokenReuseDetectedEvent`, `MemberRoleChangedEvent`, `InvitationCreatedEvent`, `OwnershipTransferredEvent`, …). `SecurityEvent`s (shared kernel, `common.audit`) go to the `teamboard.security` logger and, through `AuditEventListener`, to the append-only `audit_log` table (ADR-0023). Emails are sent by `@Async @TransactionalEventListener`s after commit. |
| Secrets in memory | Records holding passwords or tokens override `toString()`; `UserDetails` erase their hash after authentication. |
| Database access | App connects as `teamboard_app` (owns nothing, `NOBYPASSRLS`). Flyway connects separately as `teamboard_owner`. See [DATABASE.md](DATABASE.md). |

## 7. Frontend (ADR-0024)

```
frontend/src/
├── app/        App (providers), router (every page), AppLayout (nav, org switcher,
│               impersonation banner), guards (RequireAuth, OrgScope, RequireSuperAdmin)
├── features/   auth · orgs · members · projects · tasks · api-keys · audit ·
│               account-security · admin: each has api.ts, pages/, components/
└── shared/
    ├── api/    http.ts (fetch client: bearer token, single-flight refresh, 401 retry),
    │           problem.ts (RFC 7807 → ApiError with the stable code), schema.d.ts (generated)
    ├── auth/   tokenStore (memory only), AuthProvider/useAuth, usePermission/<Can>, useSudo
    ├── components/  Button, TextField, SelectField, Modal (<dialog>), Table, Alert, …
    ├── hooks/  useFragmentToken (emailed #token= links)
    └── utils/
```

```mermaid
sequenceDiagram
    autonumber
    participant B as Browser (SPA)
    participant P as Same-origin proxy (Vite / nginx)
    participant A as API
    B->>P: GET /api/auth/csrf
    P->>A: (forwarded, Host preserved)
    A-->>B: {token} + XSRF-TOKEN cookie
    B->>P: POST /api/auth/refresh (Origin, X-XSRF-TOKEN, tb_refresh cookie)
    A-->>B: {accessToken} (kept in memory) + rotated cookie
    B->>P: GET /api/orgs/{orgId}/… Authorization: Bearer …
    A-->>B: 401 (expired)
    Note over B: all concurrent 401s await ONE refresh
    B->>P: POST /api/auth/refresh
    A-->>B: new access token
    B->>P: retry once with the new token
```

Rules enforced by ESLint: features import only `shared/`; `shared/` imports no feature or app
code; no `localStorage`, `sessionStorage` or `document.cookie`; strict type-checked TypeScript,
`react-hooks` and `jsx-a11y` (strict). The nginx image sends a CSP without `'unsafe-inline'`,
`frame-ancestors 'none'`, `nosniff`, `no-referrer` and caches only the hashed assets.
