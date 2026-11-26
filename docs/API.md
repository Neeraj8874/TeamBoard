# API

Every endpoint, grouped by module, with what a caller needs to reach it. The interactive
reference is Swagger UI at `/swagger-ui.html` (only with the `dev` profile).

Conventions:

- JSON in, JSON out. Errors are RFC 7807 `application/problem+json` with
  `type: urn:teamboard:problem:<code>`, `requestId` and `timestamp`.
- Request bodies are strict: an unknown property (e.g. `role`, `orgId`, `isSuperAdmin`) is
  rejected with `400` (mass-assignment protection).
- Lists are paginated (`?page=0&size=20`, maximum `size` 100) and return
  `{content, page, size, totalElements, totalPages}`.
- **Access** column: *Public* = no authentication (`@PublicEndpoint`); *Authenticated* = a
  signed-in user's access token (`@RequireUser`; an API key gets `403`); a permission code such
  as `task:update` = `@RequirePermission`: the caller must be a member of `{orgId}` whose role
  grants it, or an API key of that org holding it in its scopes (see
  [AUTHORIZATION.md](AUTHORIZATION.md)). For every org-scoped endpoint: anonymous → `401`,
  non-member or another org's key → `404 org-not-found`, member or key without the permission →
  `403 access-denied`, another org's resource id → `404`. *Super-admin* = `@RequireSuperAdmin`.
- **Credentials:** `Authorization: Bearer <access token>`, or `X-API-Key: tb_live_...` for
  org-scoped endpoints. Sending both gives `401`.
- *No impersonation* marks security settings: an impersonation token gets
  `403 not-allowed-while-impersonating`. The same applies to every *recent auth* endpoint.
- Rate-limited endpoints return `RateLimit-Limit`, `RateLimit-Remaining`,
  `RateLimit-Reset`, and `429` + `Retry-After` when exhausted.

## Auth: `/api/auth/**` (filter chain 1)

| Method | Path | Access | Body | Success | Errors |
|--------|------|--------|------|---------|--------|
| GET | `/api/auth/csrf` | Public | – | `200 {headerName, token}` + `XSRF-TOKEN` cookie | – |
| POST | `/api/auth/signup` | Public · rate-limited | `{email, password, name}` | `202` (same for taken emails) | `400 validation-failed`, `400 weak-password`, `429` |
| POST | `/api/auth/verify-email` | Public · rate-limited | `{token}` | `204` | `400 invalid-token` |
| POST | `/api/auth/verify-email/resend` | Public · rate-limited | `{email}` | `202` (always) | `400`, `429` |
| POST | `/api/auth/login` | Public · rate-limited | `{email, password}` | `200 {accessToken, tokenType, expiresIn}` + refresh cookie, **or** for MFA accounts `200 {mfaToken, tokenType: "mfa_pending", expiresIn}` (no cookie) | `401 invalid-credentials`, `429` |
| POST | `/api/auth/mfa/verify` | Public (the `mfaToken` is the credential) · rate-limited | `{mfaToken, code}` (TOTP or backup code) | `200 {accessToken, …}` + refresh cookie | `401 invalid-mfa-challenge` (restart sign-in), `401 invalid-mfa-code` (retry; counts towards lockout), `429` |
| GET | `/api/auth/oauth/providers` | Public | – | `200 {providers: ["github", "google"]}` (empty when none configured) | – |
| POST | `/api/auth/oauth/exchange` | `tb_oauth_handoff` cookie + `Origin` + `X-XSRF-TOKEN` · rate-limited | `{code}` from the callback URL | `200` tokens + refresh cookie, **or** `{mfaToken, …}`, **or** `{linkToken, provider, expiresIn}`; clears the handoff cookie | `401 invalid-oauth-code`, `403 csrf-rejected`, `429` |
| POST | `/api/auth/oauth/link` | Public (link token + password) · rate-limited | `{linkToken, password}` | `200` tokens, or `{mfaToken, …}` for MFA accounts | `401 invalid-credentials` (counts towards lockout), `401 invalid-link-token`, `409 oauth-account-already-linked`, `429` |
| POST | `/api/auth/email-change/confirm` | Public (the emailed link) · rate-limited | `{token}` | `204`; the account moves to the new address | `400 invalid-token`, `409 email-in-use` |
| POST | `/api/auth/refresh` | Refresh cookie + `Origin` + `X-XSRF-TOKEN` · rate-limited | – | `200 {accessToken, tokenType, expiresIn}` + rotated cookie | `401 invalid-refresh-token`, `403 csrf-rejected`, `429` |
| POST | `/api/auth/password/forgot` | Public · rate-limited | `{email}` | `202` (always) | `400`, `429` |
| POST | `/api/auth/password/reset` | Public · rate-limited | `{token, newPassword}` | `204` (ends every session) | `400 invalid-token`, `400 weak-password` |

Any other method or path under `/api/auth` is denied.

### OAuth browser endpoints (filter chain 3)

| Method | Path | Notes |
|--------|------|-------|
| GET | `/oauth2/authorization/{google\|github}` | Redirects to the provider with `state`, PKCE `S256` and (Google) `nonce`; sets `tb_oauth_request` (HttpOnly, `SameSite=Lax`) |
| GET | `/login/oauth2/code/{provider}` | Provider callback. Redirects to `{frontend}/oauth/callback?code=…` (sets `tb_oauth_handoff`) or `?error=oauth-failed` / `oauth-cancelled` / `oauth-email-not-verified` / `oauth-account-unavailable` |

Both are rate-limited per IP; everything else under these prefixes is denied, as is the whole
chain when no provider is configured.

## Sessions: `/api/sessions` (filter chain 2) · no impersonation

| Method | Path | Access | Success | Errors |
|--------|------|--------|---------|--------|
| GET | `/api/sessions` | Authenticated | `200` page of `{id, ipAddress, userAgent, signedInAt, lastActiveAt, current}` | `401` |
| DELETE | `/api/sessions/current` | Authenticated | `204`; logout, clears the refresh cookie | `401` |
| DELETE | `/api/sessions` | Authenticated | `204`; logout on all devices, clears the cookie | `401` |
| DELETE | `/api/sessions/{sessionId}` | Authenticated (own sessions only) | `204` | `401`, `404 session-not-found` (also for other users' sessions) |
| POST | `/api/sessions/current/reauthenticate` | Authenticated · rate-limited per account (5 / 15 min) | `204`; this session is in sudo mode for 10 min. Body `{password?, code?}`: every factor the account has | `401`, `403 reauthentication-failed` (wrong/missing factor or locked; counts towards lockout), `429` |

**Sudo mode.** Endpoints marked *recent auth* need a credential check within the last 10 minutes
on the current session (any completed sign-in counts; a token refresh does not). Otherwise they
answer `403 reauthentication-required`: prompt for the password (and a code if
`GET /api/users/me` says `mfaEnabled`), call `reauthenticate`, and retry. Accounts with neither a
password nor MFA sign in again through their provider.

## Users: `/api/users` (filter chain 2)

Everything below except `GET /api/users/me` is a security setting: *no impersonation*.

| Method | Path | Access | Success | Errors |
|--------|------|--------|---------|--------|
| GET | `/api/users/me` | Authenticated (impersonation allowed: shows the impersonated user) | `200 {id, email, name, emailVerified, hasPassword, mfaEnabled, superAdmin}` | `401`, `404 user-not-found` |
| PUT | `/api/users/me/password` | Authenticated + **recent auth** | `204`; body `{newPassword}`; other sessions end, reset links die, owner emailed | `400 weak-password`, `403 reauthentication-required` |
| POST | `/api/users/me/email-change` | Authenticated + **recent auth** · 3 / h | `202` (always); body `{newEmail}`; link to the new address | `400 email-unchanged`, `403 reauthentication-required`, `429` |
| GET | `/api/users/me/mfa` | Authenticated | `200 {enabled, backupCodesRemaining}` | |
| POST | `/api/users/me/mfa/enrollment` | Authenticated + **recent auth** | `200 {secret, otpauthUri}` (shown once) | `409 mfa-already-enabled` |
| POST | `/api/users/me/mfa/enrollment/confirm` | Authenticated + **recent auth** | `200 {backupCodes[10]}` (shown once); other sessions end. Body `{code}` | `400 invalid-mfa-code`, `409 mfa-enrollment-not-started`, `409 mfa-already-enabled` |
| POST | `/api/users/me/mfa/backup-codes` | Authenticated + **recent auth** | `200 {backupCodes[10]}`; old codes stop working | `409 mfa-not-enabled` |
| DELETE | `/api/users/me/mfa` | Authenticated + **recent auth** | `204`; owner emailed | `409 mfa-not-enabled` |
| GET | `/api/users/me/oauth-accounts` | Authenticated | `200 [{provider, email, linkedAt}]` (at most one per provider, so not paginated) | |
| DELETE | `/api/users/me/oauth-accounts/{provider}` | Authenticated + **recent auth** | `204` | `404 oauth-account-not-found`, `409 last-sign-in-method` |

## Organizations: `/api/orgs`

| Method | Path | Access | Body | Success | Errors |
|--------|------|--------|------|---------|--------|
| POST | `/api/orgs` | Authenticated (not an API key), **verified email** | `{name}` | `201` org; caller becomes OWNER | `403 email-not-verified` |
| GET | `/api/orgs` | Authenticated | – | `200` page of `{id, name, slug, role}` (caller's orgs only) | – |
| GET | `/api/orgs/{orgId}` | `org:read` | – | `200 {id, name, slug, ownerId, createdAt}` | |
| PATCH | `/api/orgs/{orgId}` | `org:update` | `{name}` | `200` | |
| GET | `/api/orgs/{orgId}/me/permissions` | `org:read` | – | `200 {orgId, role, permissions[]}` | |
| GET | `/api/orgs/{orgId}/members` | `member:read` | – | `200` page of `{userId, name, email, role, joinedAt}` | |
| PATCH | `/api/orgs/{orgId}/members/{userId}` | `member:update-role` + role rules | `{role}` | `200` member | `403` role rule (below), `404 member-not-found` |
| DELETE | `/api/orgs/{orgId}/members/{userId}` | `member:remove` + role rules | – | `204`; access ends at once, their tasks become unassigned | `403` role rule, `404 member-not-found` |
| DELETE | `/api/orgs/{orgId}` | `org:delete` (OWNER) + **recent auth** | – | `204`; the org and everything in it are deleted; every member loses access at once | `403 reauthentication-required` |
| POST | `/api/orgs/{orgId}/ownership-transfer` | `org:transfer-ownership` + **recent auth** | `{newOwnerId}` | `200` org; new owner is OWNER, caller becomes ADMIN | `403 reauthentication-required`, `403 ownership-transfer-to-self`, `403 not-owner`, `404 member-not-found` |

**Role rules** (ADR-0015), checked after the permission: nobody changes or removes themselves
(`cannot-change-own-membership`); OWNER is never assigned and the owner never changed or removed
except by transfer (`owner-requires-transfer`); an ADMIN may grant only MEMBER or VIEWER
(`role-not-assignable`) and may manage only MEMBERs and VIEWERs (`member-not-manageable`).


## Invitations

| Method | Path | Access | Body | Success | Errors |
|--------|------|--------|------|---------|--------|
| POST | `/api/orgs/{orgId}/invitations` | `member:invite` + role rules · rate-limited per inviter (30 / h) | `{email, role}` | `201 {id, email, role, status, invitedBy, createdAt, expiresAt}`; emails a link valid 72 h; any earlier pending invitation of that address stops working | `400 invalid-email`, `403 role-not-assignable`, `403 owner-requires-transfer`, `409 already-member`, `429` |
| GET | `/api/orgs/{orgId}/invitations` | `member:invite` | – | `200` page, newest first; `status` is `PENDING`, `ACCEPTED`, `REVOKED` or `EXPIRED` | |
| DELETE | `/api/orgs/{orgId}/invitations/{invitationId}` | `member:invite` + role rules | – | `204` (no-op if already revoked or expired) | `403 role-not-assignable`, `404 invitation-not-found`, `409 invitation-not-pending` |
| POST | `/api/invitations/accept` | Authenticated, **verified email equal to the invited one** · no impersonation | `{token}` | `200 {orgId, role}` | `400 invalid-invitation` (unknown, expired, revoked or used), `403 email-not-verified`, `403 invitation-email-mismatch`, `409 already-member` |

The emailed link is `<frontend>/invitations/accept#token=…`; the token is never stored, only its
SHA-256 hash, and never appears in any response.

## Projects: `/api/orgs/{orgId}/projects`

| Method | Path | Access | Body | Success |
|--------|------|--------|------|---------|
| POST | `/api/orgs/{orgId}/projects` | `project:create` | `{name, description, archived}` | `201` |
| GET | `/api/orgs/{orgId}/projects` | `project:read` | – | `200` page, by name |
| GET | `/api/orgs/{orgId}/projects/{projectId}` | `project:read` | – | `200` |
| PATCH | `/api/orgs/{orgId}/projects/{projectId}` | `project:update` | `{name, description, archived}` | `200` |
| DELETE | `/api/orgs/{orgId}/projects/{projectId}` | `project:delete` | – | `204` (deletes its tasks and comments) |

Project response: `{id, name, description, createdBy, createdAt, archivedAt}`. Missing →
`404 project-not-found`.

## Tasks

| Method | Path | Access | Body | Success |
|--------|------|--------|------|---------|
| POST | `/api/orgs/{orgId}/projects/{projectId}/tasks` | `task:create` | `{title, description, status?, assigneeId?, dueDate?}` | `201` |
| GET | `/api/orgs/{orgId}/projects/{projectId}/tasks?status=` | `task:read` | – | `200` page, oldest first |
| GET | `/api/orgs/{orgId}/tasks/{taskId}` | `task:read` | – | `200` |
| PUT | `/api/orgs/{orgId}/tasks/{taskId}` | `task:update`, or `task:update-own` if creator/assignee | `{title, description, status, assigneeId, dueDate, version}` | `200` |
| DELETE | `/api/orgs/{orgId}/tasks/{taskId}` | `task:delete`, or `task:delete-own` if creator | – | `204` |

Task response: `{id, projectId, title, description, status, assigneeId, dueDate,
createdBy, createdAt, version}`. `PUT` is a full replacement guarded by `version`: a stale
version → `409 task-version-conflict` (a concurrent writer → `409 concurrent-update`). An
assignee who is not a member → `400 invalid-assignee`. Missing → `404 task-not-found`.

## Comments

| Method | Path | Access | Body | Success |
|--------|------|--------|------|---------|
| POST | `/api/orgs/{orgId}/tasks/{taskId}/comments` | `comment:create` | `{body}` | `201` |
| GET | `/api/orgs/{orgId}/tasks/{taskId}/comments` | `task:read` | – | `200` page, oldest first |
| DELETE | `/api/orgs/{orgId}/comments/{commentId}` | `comment:delete-any`, or `comment:delete-own` if author | – | `204` |

Comment response: `{id, taskId, authorId, body, createdAt}`. Comments cannot be edited.

## API keys: `/api/orgs/{orgId}/api-keys` (ADR-0021) · no impersonation

| Method | Path | Access | Body | Success | Errors |
|--------|------|--------|------|---------|--------|
| POST | `/api/orgs/{orgId}/api-keys` | `apikey:manage` + **recent auth** | `{name, scopes[], expiresAt?}` | `201 {apiKey, key}`: `key` is shown this once | `400 invalid-api-key-scope` (unknown or non-delegable), `400 invalid-api-key-expiry`, `403 api-key-scope-not-held`, `403 reauthentication-required` |
| GET | `/api/orgs/{orgId}/api-keys` | `apikey:manage` | – | `200` page of `{id, name, prefix, scopes, createdBy, createdAt, lastUsedAt, expiresAt, revokedAt, status}`, newest first | |
| DELETE | `/api/orgs/{orgId}/api-keys/{keyId}` | `apikey:manage` | – | `204`; the key is rejected from its next request (repeating is a no-op) | `404 api-key-not-found` |

Using a key: `X-API-Key: tb_live_<prefix>_<secret>` on any org-scoped endpoint of its org. The
key acts as its creator, limited to `scopes ∩ the creator's current permissions`. `apikey:manage`,
`org:delete` and `org:transfer-ownership` can never be scopes.

## Audit log (ADR-0023)

| Method | Path | Access | Query | Success |
|--------|------|--------|-------|---------|
| GET | `/api/orgs/{orgId}/audit-log` | `audit:read` | `action`, `actorUserId`, `resourceType`, `resourceId`, `from`, `to` (ISO-8601; `to` exclusive), `page`, `size` | `200` page of `{id, orgId, action, actorUserId, actorApiKeyId, impersonatorId, resourceType, resourceId, metadata, ip, userAgent, createdAt}`, newest first |
| GET | `/api/admin/audit-log` | Super-admin · no impersonation | as above, plus `orgId` (omit for platform entries) | `200` page |

There is no endpoint to edit or delete entries.

## Super-admin: `/api/admin` (ADR-0022) · no impersonation

| Method | Path | Access | Body | Success | Errors |
|--------|------|--------|------|---------|--------|
| GET | `/api/admin/users?email=` | Super-admin | – | `200` page of `{id, email, name, emailVerified, mfaEnabled, superAdmin, lockedUntil, createdAt}`, by email; `email` matches a substring | |
| GET | `/api/admin/users/{userId}` | Super-admin | – | `200` user | `404 user-not-found` |
| POST | `/api/admin/users/{userId}/impersonation` | Super-admin + **recent auth** | `{reason}` (10–500 chars) | `201 {impersonationId, userId, accessToken, tokenType, expiresAt}`; at most 30 min, not refreshable | `403 cannot-impersonate-self`, `403 cannot-impersonate-super-admin`, `404 user-not-found` |

## Impersonation: `/api/impersonation/current` (called with the impersonation token)

| Method | Path | Access | Success | Errors |
|--------|------|--------|---------|--------|
| GET | `/api/impersonation/current` | Authenticated | `200 {userId, userEmail, impersonatorId, impersonatorEmail, expiresAt}`, for the banner | `404 not-impersonating` |
| DELETE | `/api/impersonation/current` | Authenticated | `204`; the token stops working | `404 not-impersonating` |

## Operations

| Method | Path | Access |
|--------|------|--------|
| GET | `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness` | Public (no component details) |
| GET | `/actuator/info` | Public |
| GET | `/actuator/metrics`, `/actuator/metrics/{name}` | Super-admin's own access token (not impersonating, not an API key): `401` / `403` otherwise |
| any | any other `/actuator/**` | Not exposed (denied) |
| GET | `/v3/api-docs`, `/swagger-ui.html`, `/swagger-ui/**` | Public, `dev` profile only |

## Error codes

| `type` suffix | Status | Meaning |
|---------------|--------|---------|
| `validation-failed` | 400 | Bean Validation failed; `errors[]` lists `{field, message}`, never the rejected value |
| `bad-request` | 400 | Malformed JSON or unknown property |
| `invalid-email` | 400 | Not a plausible email address |
| `weak-password` | 400 | Password policy violation; `detail` says which rule |
| `invalid-token` | 400 | Email link token unknown, used, expired or of the wrong kind |
| `unauthenticated` | 401 | Missing or invalid access token (`WWW-Authenticate: Bearer realm="teamboard"`) |
| `invalid-credentials` | 401 | Login failed (unknown email, wrong password or locked; deliberately indistinguishable) |
| `invalid-refresh-token` | 401 | Refresh token missing, unknown, expired, revoked or reused |
| `invalid-mfa-challenge` | 401 | `mfaToken` unknown, expired or used: sign in again |
| `invalid-mfa-code` | 401 / 400 | Wrong or already used code, or locked account (sign-in, 401); code does not match the new secret (enrollment, 400) |
| `invalid-oauth-code` | 401 | OAuth handoff code unknown, expired, used, or without its browser cookie |
| `invalid-link-token` | 401 | Pending OAuth link unknown, expired or used |
| `access-denied` | 403 | Authenticated but not allowed |
| `email-not-verified` | 403 | Org creation and invitation acceptance need a verified email |
| `reauthentication-required` | 403 | Sudo mode: confirm the password at `/api/sessions/current/reauthenticate`, then retry |
| `reauthentication-failed` | 403 | Wrong or missing password/code, or the account is locked |
| `cannot-change-own-membership`, `owner-requires-transfer`, `role-not-assignable`, `member-not-manageable`, `not-owner`, `ownership-transfer-to-self` | 403 | A role-management rule refused the change (ADR-0015) |
| `invitation-email-mismatch` | 403 | Signed in with a different address than the invited one |
| `csrf-rejected` | 403 | Missing or invalid CSRF token, or missing or untrusted `Origin` |
| `session-not-found`, `user-not-found` | 404 | Not found, or not yours |
| `invalid-api-key-scope`, `invalid-api-key-expiry` | 400 | Unknown or non-delegable scope; expiry not in the future |
| `api-key-scope-not-held` | 403 | A key cannot get a permission its creator lacks |
| `api-key-not-found` | 404 | No such key in this org |
| `not-allowed-while-impersonating` | 403 | Security settings and sudo-mode actions are closed to impersonators |
| `cannot-impersonate-self`, `cannot-impersonate-super-admin` | 403 | Impersonation target refused |
| `not-impersonating` | 404 | The current token is not an impersonation |
| `org-not-found` | 404 | No such org, or the caller is not a member |
| `member-not-found`, `invitation-not-found` | 404 | Not a member / invitation of this org |
| `project-not-found`, `task-not-found`, `comment-not-found` | 404 | Not in this org (other tenants' ids look the same) |
| `invalid-assignee` | 400 | Assignee is not a member of the org |
| `invalid-invitation` | 400 | Invitation token unknown, expired, revoked or already used |
| `already-member`, `invitation-not-pending` | 409 | Already a member; invitation already accepted |
| `email-unchanged` | 400 | Email change to the current address |
| `email-in-use` | 409 | The confirmed new address was registered by someone else meanwhile |
| `mfa-already-enabled`, `mfa-not-enabled`, `mfa-enrollment-not-started` | 409 | MFA state does not allow the operation |
| `oauth-account-already-linked` | 409 | That provider account, or another of the same provider, is already linked |
| `oauth-account-not-found` | 404 | No link to that provider |
| `last-sign-in-method` | 409 | Unlinking would leave the account without any way to sign in |
| `conflict` | 409 | A database constraint rejected a concurrent write; retry |
| `task-version-conflict`, `concurrent-update` | 409 | Stale `version`; reload and retry |
| `rate-limited` | 429 | Too many requests; see `Retry-After` |
| `internal-error` | 500 | Unexpected; quote the `requestId` |
