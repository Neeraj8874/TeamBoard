# Testing

## Suites

| Suite | Naming | Gradle task | Make | Needs Docker | Runs in |
|-------|--------|-------------|------|--------------|---------|
| Unit, slice and architecture | `*Test` | `./gradlew test` | `make test` | no | `build`, CI |
| Integration (Spring context + Testcontainers Postgres 16, Redis 7 and Mailpit) | `*IT` | `./gradlew integrationTest` | `make test-it` | **yes** | `build`, CI |
| Static analysis | – | `spotlessCheck checkstyle* pmd* spotbugs*` | `make lint` | no | `build`, CI |
| Coverage gate (JaCoCo, merged unit + IT) | – | `jacocoTestCoverageVerification` | part of `make build` | yes | `build`, CI |
| Dependency vulnerabilities | – | `dependencyCheckAnalyze` | – | no (needs internet + `NVD_API_KEY`) | CI nightly and on `main` |
| Frontend unit/component (Vitest + React Testing Library + MSW, jsdom) | `*.test.ts(x)` next to the code | – (`npm test`) | `make test` | no | CI `frontend` job |
| Frontend static checks: Prettier, ESLint (strict TS, react-hooks, jsx-a11y, architecture zones), `tsc --noEmit`, generated API types current | – | – (`npm run verify` runs all + tests + build) | `make lint` | no | CI `frontend` job |
| API contract: backend OpenAPI = `frontend/openapi/openapi.json` | `OpenApiContractIT` | `./gradlew integrationTest` | `make test-it` | yes | `build`, CI |
| E2E (Playwright, Chromium) against the Docker stack + Mailpit + demo data | `frontend/e2e/*.spec.ts` | – (`npm run e2e`) | `make e2e` (after `make up`) | yes | CI `e2e` job |
| Security demo (20 self-checking steps) | `scripts/demo.mjs` | – | `make demo` | yes (stack) | manual |

`./gradlew build` runs every backend suite above except dependency-check, so a green `build`
means every test, rule and gate passed.

Both test tasks share `src/test/java`, which mirrors `src/main/java` package by package.
They are split by class-name suffix.

## Conventions

- Arrange–Act–Assert with a blank line between sections.
- Names: `shouldReturn404_whenTaskBelongsToAnotherOrg` (Checkstyle enforces the
  `should…_when…` shape in tests and plain lowerCamelCase in main code).
- AssertJ for assertions. JUnit 5 parameterized tests for matrices.
- No key material is committed, not even for tests: `support/GeneratedKeyMaterial`
  creates RSA and AES keys at runtime.
- Integration tests extend `support/AbstractIntegrationTest`. Its singleton Postgres,
  Redis and Mailpit containers start once per JVM. Postgres is initialised by the **same** role script
  docker-compose uses, so tests run as the non-owner `teamboard_app`, exactly as in
  production. An in-memory database is not acceptable because RLS must be tested for real.

## Coverage gate

Line coverage **≥ 85 %** per package under `com.teamboard.auth*`, `security*`, `membership*`,
`apikey*` (the spec), plus `invitation*` (it grants memberships), `audit*` and `admin*`
(accountability and impersonation), measured over the merged unit + integration run. The gate was
checked for effectiveness by temporarily including an 85.7 %-covered package with a 90 %
threshold: the build failed as expected.

Current (Phase 7), merged unit + integration line coverage of the gated packages:

| Package | Line coverage |
|---------|---------------|
| `auth.api` / `.application` / `.domain` / `.infrastructure` | 91 % / 98 % / 92 % / 97 % |
| `auth.application.mfa` / `.oauth` / `.account` | 93 % / 98 % / 96 % |
| `auth.domain.mfa` / `.oauth` | 94 % / 88 % |
| `membership.api` / `.application` / `.domain` / `.infrastructure` | 97 % / 98 % / 99 % / 98 % |
| `invitation.api` / `.application` / `.domain` / `.infrastructure` | 92 % / 98 % / 100 % / 100 % |
| `apikey.api` / `.application` / `.domain` / `.infrastructure` | 97 % / 97 % / 97 % / 100 % |
| `audit.api` / `.application` / `.domain` / `.infrastructure` | 100 % / 94 % / 100 % / 100 % |
| `admin.api` / `.application` / `.domain` / `.infrastructure` | 98 % / 100 % / 100 % / 100 % |
| `security.config` / `.jwt` / `.ratelimit` / `.oauth` | 100 % / 96 % / 95 % / 89 % |
| `security.authentication` / `.authorization` / `.apikey` | 94 % / 98 % / 97 % |

## Test support

| Class | Purpose |
|-------|---------|
| `support/AbstractIntegrationTest` | Singleton containers; injects datasource (app role), Flyway (owner role), Redis, SMTP and generated keys. Exposes `SIGNING_KEY` (for forging tokens in attack tests) and `MAILBOX`. |
| `support/AuthTestClient` | Drives the auth API like the SPA: signup → read the email → verify, login, CSRF fetch, browser-like refresh. **Each instance uses a random client IP**, so per-IP rate limits never couple tests. |
| `support/MailpitClient` | Reads delivered emails through the Mailpit API and extracts `#token=` links. |
| `support/OrgTestClient` | Creates orgs, projects, tasks, comments and invitations through the API; a generic `call(token, method, path, body)`; and a back door that adds users and members directly as the schema owner (bypassing RLS), so suites other than `InvitationIT` stay fast. |
| `support/Problems` | `problemType("…")` matcher for RFC 7807 responses. |
| `support/ApiKeyTestClient` | Creates API keys through the API (caller must be in sudo mode) and calls endpoints with `X-API-Key`. |
| `support/AuthenticationFixtures` | Ordinary and impersonation (`act` claim) authentications for unit tests. |
| `support/PropertyFixtures` | Valid `AuthProperties` / `RateLimitProperties` for unit tests. |
| `support/GeneratedKeyMaterial`, `support/BeanValidation` | Runtime RSA/AES keys; Bean Validation helper. |
| `support/FakeOAuthProvider` | Local Google (OIDC: token endpoint, RS256-signed ID tokens, JWKS, user-info) and GitHub (`/user`, `/user/emails`) on the JDK HTTP server. Every IT runs with both providers configured against it. Records the PKCE `code_verifier` it receives. |
| `support/OAuthTestClient` | Drives the browser flow: authorization redirect (parameters + request cookie), callback, SPA landing (code + handoff cookie), and the CSRF-protected exchange. |
| `support/MfaTestClient`, `support/TotpCodes` | Enrolls users through the API; two-step sign-in. `TotpCodes` is an **independent** RFC 6238 implementation, so tests never check `Totp` against itself. `allowTotpReuse` (DB back door) avoids waiting 30 s between TOTP sign-ins; replay protection is tested without it. |

## Test inventory

| Area | Unit tests (`*Test`) | Integration tests (`*IT`) |
|------|----------------------|---------------------------|
| Error handling | `GlobalExceptionHandlerTest` (category → status, generic 500, no rejected values, security exceptions re-thrown, `Retry-After`), `ProblemDetailFactoryTest`, `ProblemDetailSecurityHandlersTest` (401/403/CSRF problems) | – |
| Logging & correlation | `SensitiveDataMaskerTest`, `LogMaskingConvertersTest`, `RequestIdFilterTest`, `AsyncConfigTest` | `BaselineSecurityIT` (request-ID echo) |
| Configuration | `JwtPropertiesTest`, `CryptoPropertiesTest`, `AuthPropertiesTest` (spec bounds, cookie-name injection, session cap ≥ TTL), `WebSecurityPropertiesTest`, `ProductionReadinessVerifierTest` (incl. https email links), `RateLimitingTest` (every policy configured) | `ApiDocsDisabledIT` |
| Domain | `UserTest` (lockout thresholds and expiry, reset lifts lock), `EmailAddressTest`, `PasswordPolicyTest`, `AuthTokensTest` (families, rotation, expiry, single-use, sliding + absolute lifetime), `UuidV7GeneratorTest`, `TokenCryptoTest` | – |
| Signup & verification | `SignupServiceTest` (existing email → notice, hashing on both paths, concurrent duplicate), `VerificationTokensTest` | `SignupIT`: full flow through Mailpit; only Argon2 and token hashes stored; mass assignment rejected; common/short passwords; used/unknown links; resend supersedes |
| Login & lockout | `LoginServiceTest`, `LoginAttemptRecorderTest`, `ResponseTimeEqualizerTest` | `LoginIT`: cookie flags, identical problems, timing floor, lockout + email, parallel guesses, rate limits per IP and per account, oversize passwords, hash upgrade |
| Refresh & sessions | `RefreshTokenServiceTest`, `SessionRevokerTest`, `SessionManagementServiceTest` | `RefreshTokenIT`, `SessionsIT`, `ExpiredTokenPurgeJobIT` |
| Password reset | `PasswordResetServiceTest` | `PasswordResetIT` |
| JWT | `RevokedSessionValidatorTest` (fail closed), `AccessTokenAuthenticationConverterTest`, `JwtKeyRingTest` | `JwtAttackIT` |
| Browser security | `OriginVerificationFilterTest` | `CorsIT`, `RefreshTokenIT` (CSRF), `BaselineSecurityIT` (headers, deny-by-default) |
| Rate limiting | `RateLimitingTest` (headers, rejection, hashed keys) | `LoginIT` |
| Email | `MailRenderingTest` (fragment links, every template, no body in logs) | via `MailpitClient` in the ITs |
| Database | – | `TeamBoardApplicationIT` (role model) |
| RBAC | `RolePermissionsTest` (pins the matrix), `ActorTest` (key scopes ∩ creator role), `TaskPolicyTest` (task and comment ownership), `PermissionAuthorizationManagerTest` (grant/deny/404, binding, any-of, fail closed, API keys: scopes, creator role, other org, creator gone), `MembershipLookupTest` (cache) | `AuthorizationMatrixIT` (232 cases) |
| API keys | `ApiKeyCredentialTest` (format, SHA-256 of the whole key, strict parsing, masked `toString`, generator), `ApiKeyTest` (constant-time match, expiry, revocation, usage throttling), `ApiKeyScopesTest` (unknown, empty, non-delegable, creator-held), `ApiKeyAuthenticationFilterTest` (no header, valid, invalid, key + bearer) | `ApiKeyIT` (shown once + hash only, scopes enforced, other org 404, revoked/expired 401, identical failures, no account-level endpoints, no key management or sudo, key + bearer 401, invalid scopes, sudo + permission to create, follows the creator's role and membership, last use, foreign revoke 404) |
| Audit log | `AuditEntryTest` (actor from the security context, subject fallback) | `AuditLogIT` (sign-in success and failure, role change with actor/target/roles, every delete, API key as actor, org isolation, `audit:read`, filter validation, append-only for app role and owner, RLS in raw SQL) |
| Demo data | – | `DemoDataSeederIT` (every documented account signs in with the documented password, roles and super-admin flag, MFA account needs the documented TOTP secret, idempotent); `ProductionReadinessVerifierTest` (`prod` refuses seeding) |
| Mass assignment | – | `MassAssignmentIT` (12 endpoints × 8 privileged fields: `role`, `orgId`, `isSuperAdmin`, `superAdmin`, `createdBy`, `ownerId`, `userId`, `id` → 400) |
| API contract | – | `OpenApiContractIT` (live OpenAPI document = the snapshot the SPA's types are generated from) |
| Super-admin & impersonation | `SuperAdminAuthorizationManagerTest`, `ImpersonationRestrictionAuthorizationManagerTest` (incl. sudo mode), `ImpersonatorSessionValidatorTest` (malformed, self, revoked admin session, fail closed), `ImpersonationPolicyTest` | `ImpersonationIT` (acts as the user ≤ 30 min with `act`, every security setting closed, audit of start + every request + impersonator on business events, describe/end, ends with the admin's session, reason + sudo, self / super-admin / unknown refused), `SuperAdminAccessIT` (admin API for super-admins only, platform audit view, Actuator, app role cannot grant the flag) |
| Role management | `RoleAssignmentPolicyTest` (who may grant and manage what, every refusal reason), `MemberAdministrationServiceTest` (rules re-checked on the locked current role, demote-before-promote, not-found cases), `MembershipRegistryTest` (evict now and after completion, never cache before commit) | `MemberManagementIT` (immediate effect, admin limits, no self-change, one OWNER, removal ends access and unassigns tasks), `OwnershipTransferIT` (role swap, sudo mode, per-session, permission before password, only to another member, concurrent transfers) |
| Invitations | `InvitationTest` (status over time, never OWNER) | `InvitationIT` (accept with role, fragment link + hash-only storage, case-insensitive email, single use, mismatch, unverified, expired/revoked/unknown, re-invite supersedes, role rules, existing member, revoke rules, foreign org 404, rate limit) |
| Sudo mode | `RecentAuthenticationTest` (window boundary, fail closed, login counts), `ReauthenticationServiceTest` (lockout counting, locked account, rate limit first), `RecentAuthenticationAuthorizationManagerTest` | `ReauthenticationIT` (wrong passwords lock the account, rate limit, bounded password), `OwnershipTransferIT` |
| MFA | `TotpTest` (RFC 6238 vectors, ±1 drift, replay of last/earlier steps, otpauth URI), `BackupCodeTest`, `Base32Test` (RFC 4648 vectors), `AesGcmCipherTest` (fresh IV, tamper, wrong key/context), `MfaSecretConverterTest`, `LoginCompletionTest` (challenge without session, link deferred) | `MfaLoginIT` (mfa_pending only, mfa_pending rejected on the API, single-use token, TOTP replay, backup codes once and case-insensitive, lockout after 5 codes, password success does not clear the count), `MfaEnrollmentIT` (valid code required, 10 codes, ciphertext + hashes at rest, other sessions end, sudo mode everywhere, reauth needs the code, disable + notice, regeneration) |
| OAuth | `OAuthIdentityTest` (normalisation, sanitising, verified-only), `OAuthClientRegistrationsTest` (off without client ids, defaults + overrides, missing extractor fails startup), `GoogleUserInfoExtractorTest`, `OAuthSignInServiceTest` (linked, link required never silent, create, unverified refused) | `OAuthLoginIT` (providers, PKCE S256 verified at the token endpoint, state/nonce, cookie flags, new account, single-use code, code burnt without cookie, exchange needs CSRF, login CSRF, replayed callback, unverified Google/GitHub email, GitHub numeric id + verified primary email, MFA via OAuth), `OAuthAccountLinkingIT` (link needs password, once, with notice; lockout; second account of a provider; last sign-in method; sudo to unlink) |
| Account security | `ReauthenticationServiceTest` (every factor: password, password + code, code only, neither) | `AccountSecurityIT` (password change keeps only this session, kills reset links, policy, sudo; email change only after confirmation, old address notified masked, old links die, taken address answered the same, unchanged address) |
| Tenancy | `OrganizationTest` (slugs, archive) | `TenantIsolationIT` (IDOR, RLS bypass, Hibernate filter, invitations RLS, membership and organization write policies, token-lookup function), `OrganizationIT`, `OrganizationDeletionIT` (cascade, cached roles evicted, owner only, sudo), `TaskIT` (optimistic locking, assignee policy, cascade, mass assignment) |
| Architecture | `LayeredArchitectureTest`, `ControllerRulesTest` (incl. `@RequiresRecentAuth` only next to a real check, `@RequireSuperAdmin` on all of `/api/admin`, no `@AuthenticationPrincipal` on org-scoped endpoints), `CodingRulesTest`, `TenancyRulesTest` (no `findById` on tenant repositories, `orgId` on every permission check, tenant entities incl. `apikey`), `AuditLogRulesTest` (no update/delete in `audit`) | – |

## Attack test catalogue

Every item of the spec's required list, and more. ✅ = implemented and passing.

| Attack | Expected | Test |
|--------|----------|------|
| Expired JWT | 401 | ✅ `JwtAttackIT.shouldReject_expiredToken` |
| Tampered JWT payload | 401 | ✅ `JwtAttackIT.shouldReject_tamperedPayload` |
| `alg: none` | 401 | ✅ `JwtAttackIT.shouldReject_algNone` |
| Wrong signing key (our `kid`) | 401 | ✅ `JwtAttackIT.shouldReject_tokenSignedByAnotherKeyClaimingOurKid` |
| Unknown `kid` | 401 | ✅ `JwtAttackIT.shouldReject_unknownKid` |
| HS256 keyed with our public key (algorithm confusion) | 401 | ✅ `JwtAttackIT.shouldReject_hmacTokenKeyedWithOurPublicKeyAlgorithmConfusion` |
| Wrong issuer / audience | 401 | ✅ `JwtAttackIT.shouldReject_wrongIssuer`, `shouldReject_wrongAudience` |
| Missing `sid`, wrong `typ` (e.g. a future `mfa_pending` token) | 401 | ✅ `JwtAttackIT` |
| Token in the query string | ignored → 401 | ✅ `JwtAttackIT.shouldIgnoreTokensInTheQueryString` |
| Revoked session's still-unexpired access token | 401 | ✅ `JwtAttackIT.shouldReject_revokedSessionsStillUnexpiredAccessToken`, `SessionsIT` |
| Refresh-token reuse | whole family revoked, its access tokens 401 | ✅ `RefreshTokenIT.shouldRevokeTheWholeFamily_whenARotatedTokenIsReused` |
| CSRF on refresh: no token / forged token / no Origin / foreign Origin | 403 | ✅ `RefreshTokenIT` (4 tests), `CorsIT` |
| Mass assignment (`role`, `isSuperAdmin`, `ownerId`, `orgId`, `createdBy` in a body) | 400 | ✅ `MassAssignmentIT` (every authenticated endpoint with a body), `SignupIT`, `OrganizationIT.shouldRejectMassAssignmentOfOwnerOrId`, `TaskIT.shouldRejectMassAssignmentOfCreatorOrProject` |
| IDOR: org A user requests org B's task/project/comment by id | 404 | ✅ `TenantIsolationIT.shouldReturn404_whenTaskBelongsToAnotherOrg`, `…ProjectOrCommentBelongsToAnotherOrg`, `…WritingToAnotherOrgsResources` |
| Non-member requests any path of an org | 404 (same as a non-existent org) | ✅ `TenantIsolationIT.shouldReturn404_forEveryPathOfAnOrgTheCallerDoesNotBelongTo`, `AuthorizationMatrixIT` |
| RLS: app-level filtering bypassed (raw SQL), cross-tenant read / update / insert | no rows / 0 rows / RLS error | ✅ `TenantIsolationIT.shouldHideOtherTenantsRows_evenFromRawSqlThatBypassesTheApplication`, `shouldShowNothing_whenNoTenantIsBound`, `shouldRefuseToWriteIntoAnotherTenant_evenWithRawSql` |
| Assigning a task to a user of another org | 400 | ✅ `TenantIsolationIT.shouldRejectAnAssigneeFromAnotherOrg` |
| Lost update (stale version) | 409 | ✅ `TaskIT.shouldRejectAStaleVersion_withConflict` |
| Brute force: 6th failed login | locked, rate-limit headers present | ✅ `LoginIT.shouldLockAccount_afterFiveFailuresEvenAgainstTheCorrectPassword` |
| Parallel brute force | all failures counted | ✅ `LoginIT.shouldCountParallelGuesses_soConcurrencyCannotBypassTheLockout` |
| User enumeration (login, signup, forgot password, resend) | identical status, body and floor timing | ✅ `LoginIT`, `SignupIT`, `PasswordResetIT` |
| Session IDOR (revoke another user's session) | 404 | ✅ `SessionsIT.shouldAnswer404_forAnotherUsersSessionOrAnUnknownOne` |
| Link-type confusion (verify token used for reset) | 400 | ✅ `PasswordResetIT`, `VerificationTokensTest` |
| Privilege escalation: ADMIN promotes to ADMIN/OWNER, invites an ADMIN, demotes/removes another ADMIN or the OWNER | 403 | ✅ `MemberManagementIT.shouldLetAnAdminManageOnlyMembersAndViewers`, `shouldKeepExactlyOneOwner_changedOnlyByTransfer`, `InvitationIT.shouldApplyTheRoleAssignmentRules_toInvitations` |
| Self-escalation / self-change | 403 | ✅ `MemberManagementIT.shouldNeverLetAnyoneChangeOrRemoveThemselves` |
| Stale cached role used to escalate | refused on the locked current role | ✅ `MemberAdministrationServiceTest.shouldDecideOnTheLockedCurrentRole_notTheCachedOne` |
| Removed member keeps access via the role cache | 404 on the very next request | ✅ `MemberManagementIT.shouldEndAccessAndUnassignTasks_whenAMemberIsRemoved` |
| Invitation: forwarded link used by another account, unverified account, replayed / expired / revoked token | 403 / 403 / 400 | ✅ `InvitationIT` |
| Invitation token at rest / in API responses | hash only, never returned | ✅ `InvitationIT.shouldEmailTheTokenInALinkFragment_andStoreOnlyItsHash` |
| RLS: write own membership of another org from the wrong tenant; read another tenant's invitations | 0 rows / hidden | ✅ `TenantIsolationIT.shouldNeverLetAUserWriteTheirMembershipOfAnotherOrg_fromTheWrongTenant`, `shouldHideAnotherTenantsInvitations_evenFromRawSql` |
| Ownership transfer without re-authentication; sudo mode from another session | 403 `reauthentication-required` | ✅ `OwnershipTransferIT.shouldRequireARecentPasswordCheck`, `shouldScopeSudoModeToOneSession` |
| Password guessing through re-authentication with a stolen access token | lockout after 5, rate limit | ✅ `ReauthenticationIT` |
| Concurrent ownership transfers | exactly one succeeds | ✅ `OwnershipTransferIT.shouldLetOnlyOneOfTwoConcurrentTransfersSucceed` |
| API key with `task:read` scope tries `task:delete` | 403 | ✅ `ApiKeyIT.shouldActOnlyWithinItsScopes`, `AuthorizationMatrixIT` (unscoped key) |
| API key used on another org; on account-level, admin or sudo endpoints | 404; 403 | ✅ `ApiKeyIT.shouldReturn404_whenUsedOnAnotherOrg`, `shouldNeverReachAccountLevelEndpoints`, `shouldNotManageKeys_orPerformSudoActions` |
| API key outliving revocation, expiry or its creator's membership; creator demoted | 401; 403 | ✅ `ApiKeyIT.shouldStopWorkingImmediately_whenRevoked`, `shouldReject_anExpiredKey`, `shouldFollowItsCreatorsCurrentRole` |
| Key scopes beyond the creator, or non-delegable (`apikey:manage`, `org:delete`, transfer) | 403 / 400 | ✅ `ApiKeyScopesTest`, `ApiKeyIT.shouldRefuseScopes_thatAreUnknownOrNonDelegable` |
| API key plus a bearer token (credential confusion) | 401 | ✅ `ApiKeyIT.shouldRefuse_bothAKeyAndABearerToken` |
| API key at rest | SHA-256 only | ✅ `ApiKeyIT.shouldShowTheKeyOnce_andStoreOnlyItsHash` |
| `mfa_pending` token on a normal API | 401 | ✅ `MfaLoginIT.shouldRejectTheMfaPendingToken_onTheApi` |
| TOTP code replay; backup code reuse | 401 | ✅ `MfaLoginIT.shouldRejectAReplayedTotpCode`, `shouldAcceptEachBackupCodeOnce_inAnyCaseAndSpacing` |
| Second-factor brute force (incl. re-entering the password to reset the counter) | locked after 5 | ✅ `MfaLoginIT.shouldLockTheAccount_afterFiveWrongCodes`, `shouldNotClearTheFailureCount_whenOnlyThePasswordSucceeds` |
| Stolen access token enrolls its own authenticator / reads backup codes / disables MFA | 403 `reauthentication-required` | ✅ `MfaEnrollmentIT.shouldRequireSudoMode_forEveryChange` |
| OAuth login CSRF (callback without the browser-bound request) | `?error=oauth-failed` | ✅ `OAuthLoginIT.shouldRefuseACallbackWithoutTheRequestCookie_loginCsrf` |
| OAuth code interception (code used without its cookie; reused) | 401, code burnt | ✅ `OAuthLoginIT.shouldBurnACodePresentedWithoutItsBrowserCookie`, `shouldAcceptTheCodeOnlyOnce` |
| Account takeover through a provider email (silent linking; unverified email) | link needs password; unverified refused | ✅ `OAuthAccountLinkingIT`, `OAuthLoginIT.shouldNeverCreateAnAccount_fromAnUnverifiedEmail` |
| Tokens in URLs | none | ✅ `OAuthLoginIT.shouldCreateAVerifiedAccountWithoutPassword_forANewGoogleUser` |
| Email change used to enumerate accounts | always 202 | ✅ `AccountSecurityIT.shouldAnswerTheSame_forAnAddressThatIsAlreadyTaken` |
| Old mailbox regains the account after an email change | old links invalid | ✅ `AccountSecurityIT.shouldInvalidateLinksSentToTheOldAddress` |
| Org deletion by non-owner / without sudo / from another tenant (raw SQL) | 403 / 403 / 0 rows | ✅ `OrganizationDeletionIT`, `TenantIsolationIT.shouldNeverLetAMemberRenameOrDeleteTheirOrg_fromAnotherTenant` |
| Impersonation token on security settings (sessions, MFA, password, email, providers, API keys, invitation acceptance, sudo endpoints, admin API) | 403 `not-allowed-while-impersonating` | ✅ `ImpersonationIT.shouldCloseEverySecuritySetting_toTheImpersonator` |
| Impersonation outliving its end, or the super-admin's logout | 401 | ✅ `ImpersonationIT.shouldDescribeAndEnd_theCurrentImpersonation`, `shouldEndWithTheSuperAdminsOwnSession` |
| Forged or malformed `act` claim | 401 | ✅ `ImpersonatorSessionValidatorTest` |
| Ordinary user, API key or impersonator on the admin API or Actuator | 401/403 | ✅ `SuperAdminAccessIT.shouldKeepTheAdminApi_fromEveryoneElse`, `shouldOpenActuator_onlyToSuperAdmins` |
| Application grants itself super-admin | `permission denied` | ✅ `SuperAdminAccessIT.shouldNeverLetTheRuntimeRoleGrantSuperAdmin` |
| Tampering with the audit log (app role or owner) | `permission denied` / trigger error | ✅ `AuditLogIT.shouldBeAppendOnly_forTheRuntimeRoleAndEvenTheOwner` |
| Failed login hidden by a rollback | still audited | ✅ `AuditLogIT.shouldRecordFailedAndSuccessfulSignIns_onThePlatformLog` |

## Frontend tests

| Test | What it proves |
|------|----------------|
| `shared/auth/tokenStore.test.ts` | Tokens never touch localStorage, sessionStorage or cookies; the impersonation token takes precedence; listeners and clear work |
| `shared/api/http.test.ts` | Bearer header; **three concurrent 401s → one refresh** (with the CSRF header) → every request retried; failed refresh → session lost and tokens forgotten; an ended impersonation is dropped **without** refreshing into the admin; public endpoints never get the token; problem code and `Retry-After` parsed; start-up and request refreshes shared |
| `shared/auth/AuthContext.test.tsx` | Silent session restore from the cookie on load; anonymous when there is none |
| `shared/auth/permissions.test.tsx` | `<Can>` shows children only with the permission, the fallback otherwise, "any of" lists; `usePermission` is false while loading |
| `shared/auth/sudo.test.tsx` | `reauthentication-required` → password dialog → `reauthenticate` → action retried; cancelling gives up |
| `features/auth/pages/LoginPage.test.tsx` | Accessible validation (labels, `aria-invalid`, described errors); sign-in; MFA step with the challenge kept out of the URL; announced failure; OAuth buttons only when configured |

Network calls are mocked with MSW (`src/test/server.ts`); an unexpected request fails the test.

## End-to-end tests (Playwright)

Run against the real stack (`make up`; CI starts it with `docker compose up --build --wait`):
the nginx SPA, the API, Mailpit and the dev-profile demo data. `make e2e` first clears the
per-IP rate-limit buckets: in Docker every request reaches the backend from nginx's address.

| Spec | Journey |
|------|---------|
| `onboarding.spec.ts` | **The spec's flow:** signup → verify (link read from the Mailpit API) → login (no token in browser storage) → create org, project, task → invite a member → the member signs up, opens the invitation link, signs in and returns to it → accepts → the UI hides what a MEMBER cannot do (new project, delete, edit others' tasks, invite) → the **API refuses it too** (403 on project creation, invitation, audit log) |
| `mfa.spec.ts` | **MFA enrollment and login:** enable TOTP from account security (QR code, code computed by an independent RFC 6238 implementation), 10 backup codes, sign out, sign in → MFA step, a wrong code is announced, the enrolment step is replay-protected, the next step's code signs in |
| `security.spec.ts` | On the demo data: the refresh cookie is `HttpOnly; SameSite=Strict; Path=/api/auth/refresh` and restores the session after a reload; another tenant's org by direct URL shows not-found; the seeded MFA account needs the documented secret; super-admin impersonation shows the banner, closes account security and exits back to the admin |

Failures keep a trace, screenshot and the HTML report (uploaded by CI).

## Authorization matrix

`AuthorizationMatrixIT` runs every org-scoped endpoint (29, listed in `AuthorizationMatrix`
and `AuthorizationMatrixAdministration`) against every caller type: OWNER, ADMIN, MEMBER,
VIEWER, an authenticated non-member (owner of another org), anonymous, and two API keys made by
the OWNER: one with every delegable scope, one with only `org:read`. That is 232 cases. Each
case seeds fresh resources, so destructive cases are independent. The expected status is
derived, not hand-written per cell:

| Caller | Expected |
|--------|----------|
| role allowed by the endpoint | its success status (200/201/204) |
| other member roles | 403 |
| non-member | 404 |
| anonymous | 401 |
| API key whose scopes include the endpoint's permission | the OWNER's status (the key acts as its creator) |
| API key without that scope, or for a non-delegable permission (`apikey:manage`) | 403 |

`*_OWN` permissions appear as paired rows ("update someone else's task" vs "update a
member's own task"), so ownership is part of the matrix. Role-management endpoints act on a
fresh MEMBER target per case. Ownership transfer is the one org-scoped endpoint left out: a
successful call changes the roles every later case relies on, so `OwnershipTransferIT` covers
each caller type instead. Org deletion is left out for the same reason (`OrganizationDeletionIT`).
User-scoped endpoints are covered by `SessionsIT`, `OrganizationIT`, `InvitationIT` (accept)
`ReauthenticationIT`, `MfaEnrollmentIT`, `AccountSecurityIT` and `OAuthAccountLinkingIT`; the
admin API by `SuperAdminAccessIT` and `ImpersonationIT`.
