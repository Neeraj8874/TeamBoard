# Authentication

How TeamBoard proves who a caller is. *What* a caller may do (org roles, permissions) is
covered in `AUTHORIZATION.md` (Phase 2). Roles are never part of authentication (ADR-0008).

> Status: **Phase 5.** Signup, email verification, password login, access/refresh tokens
> with rotation and reuse detection, sessions, logout, password reset, lockout, rate
> limiting, sudo mode (§11), TOTP MFA (§12), OAuth sign-in with Google and GitHub (§13),
> password/email changes (§14), API keys (§15) and impersonation tokens (§16) are implemented.

## 1. Credentials at a glance

| Credential | Format | Lifetime | Where the client keeps it | Where the server keeps it |
|------------|--------|----------|---------------------------|---------------------------|
| Password | user-chosen, 12–128 characters, not on the common-password list | until changed | nowhere | Argon2id hash (`{argon2}$argon2id$v=19$m=19456,t=2,p=1$…`) |
| Access token | JWT, RS256, `typ: at+jwt` | 15 min (`teamboard.jwt.access-token-ttl`, max 60 min) | **memory only** (never `localStorage`) | nothing; session id checked against the Redis deny-list |
| Refresh token | opaque, 256 random bits, base64url (43 chars) | 7 days per token, sliding; 30 days absolute per session | `HttpOnly` cookie, invisible to JavaScript | SHA-256 hash in `refresh_tokens` |
| CSRF token | random | per browser session | from `GET /api/auth/csrf` (body) + `XSRF-TOKEN` cookie | nothing (double-submit) |
| Email link token | opaque, 256 bits | verify 24 h, reset 30 min, email change 1 h | in the email link's URL **fragment** | SHA-256 hash in `verification_tokens` |
| TOTP secret | 160 bits, base32 | until MFA is disabled | the user's authenticator app | AES-256-GCM ciphertext in `users.mfa_secret` (ADR-0019) |
| Backup code | 16 chars Crockford base32 (80 bits) | single use | printed / password manager | SHA-256 hash in `mfa_backup_codes` |
| `mfa_pending` token | opaque, 256 bits (not a JWT) | 5 min, single use | memory, between the two login steps | SHA-256 key in Redis (`tb:mfa-pending:`) |
| OAuth handoff code | opaque, 256 bits | 60 s, single use, bound to an HttpOnly cookie | `?code=` of the SPA callback URL | SHA-256 key in Redis (`tb:oauth-handoff:`) |
| OAuth link token | opaque, 256 bits | 10 min, single use | memory | SHA-256 key in Redis (`tb:oauth-link:`) |

### Access token

```text
Header:  { "alg": "RS256", "kid": "key-20261124120000", "typ": "at+jwt" }
Claims:  { "iss": "https://teamboard.local", "aud": ["teamboard-api"],
           "sub": "<user id>", "sid": "<session id>", "jti": "<random>",
           "iat": 1795577415, "exp": 1795578315 }
```

No roles, no email, no name: a JWT is readable by anyone who holds it. `jti` makes every
token unique (RFC 9068). It is not a deny-list key; revocation works per **session**
(`sid`).

**Validation** (`JwtConfig`), all of which must pass, otherwise the response is a generic
401 `unauthenticated`:

1. Signature algorithm is exactly RS256. `alg: none`, HS256 keyed with our public key
   (algorithm confusion) and every other algorithm are rejected.
2. The key is selected by `kid` from our key ring (active + previous public keys). An
   unknown `kid`, or a token signed by another key that claims our `kid`, is rejected.
3. JOSE `typ` is `at+jwt`. Future token kinds (the Phase 4 `mfa_pending` token) use another
   type and can never pass as access tokens.
4. `exp` is present and in the future (30 s clock skew), and `iat` is plausible.
5. `iss` equals `teamboard.jwt.issuer`; `aud` contains `teamboard.jwt.audience`.
6. `sub` is present.
7. `sid` is a UUID and is **not** on the Redis revoked-session list. If Redis is
   unreachable, the token is rejected (fail closed).

Tokens are accepted only from the `Authorization: Bearer` header, never from a query
parameter.

### Refresh-token cookie

```text
Set-Cookie: tb_refresh=<43 chars>; Path=/api/auth/refresh; Max-Age=604800;
            Secure; HttpOnly; SameSite=Strict
```

| Attribute | Why |
|-----------|-----|
| `HttpOnly` | XSS cannot read or exfiltrate the long-lived credential. |
| `Secure` | Never sent over plain HTTP. Configurable only so local HTTP can work; the `prod` profile refuses to start without it. Browsers treat `http://localhost` as secure, so it stays on in `dev`. |
| `SameSite=Strict` | Never attached to cross-site requests: the first CSRF layer. |
| `Path=/api/auth/refresh` | Sent to the one endpoint that needs it, nowhere else. Not configurable. |

## 2. Signup and email verification

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant SPA
    participant API as Backend
    participant DB as PostgreSQL
    participant M as Mail (async)
    U->>SPA: email, password, name
    SPA->>API: POST /api/auth/signup
    API->>API: rate limit (IP, then account)<br/>password policy (length, block-list, not the email)
    Note over API: start the response-time floor (400 ms)
    API->>API: Argon2id hash (on every path)
    alt new email
        API->>DB: INSERT user (unverified) + verification token hash
        API-->>M: after commit: "Verify your email" with /verify-email#token=…
    else email already registered
        API-->>M: after commit: "Someone tried to sign up with your email"
    end
    Note over API: wait until the floor has passed
    API-->>SPA: 202 Accepted (identical in both cases)
    U->>SPA: opens the link
    SPA->>API: POST /api/auth/verify-email {token}
    API->>DB: SELECT … FOR UPDATE by SHA-256(token)<br/>type, expiry and single use checked<br/>mark used, set email_verified_at
    API-->>SPA: 204 (or 400 invalid-token)
```

- Unverified users **can** log in (spec), but cannot create orgs or accept invitations
  (enforced from Phase 2/3).
- Requesting a new link (`POST /api/auth/verify-email/resend`) supersedes older ones. The
  endpoint answers 202 whether the address is unknown, verified or unverified.
- The token is in the URL **fragment** (`#token=`): browsers never send fragments to
  servers, so it cannot leak into access logs, proxies or `Referer` headers. The SPA reads
  it, posts it, and should remove it from the address bar.

## 3. Login

```mermaid
sequenceDiagram
    autonumber
    participant SPA
    participant API as LoginService
    participant AM as AuthenticationManager<br/>(DaoAuthenticationProvider)
    participant DB as PostgreSQL
    participant R as Redis
    SPA->>API: POST /api/auth/login {email, password}
    API->>R: rate limit: per IP (interceptor), per account (service)
    Note over API: start the response-time floor
    API->>AM: authenticate(email, password)
    AM->>DB: load user (unknown email → dummy hash compare)
    AM->>AM: Argon2 verify, THEN lock check
    alt wrong password / unknown email
        API->>DB: SELECT … FOR UPDATE; failed_login_count++<br/>5th failure → locked_until = now + 15 min (+ email notice)
        API-->>SPA: 401 invalid-credentials
    else locked (even with the right password)
        API-->>SPA: 401 invalid-credentials (same body)
    else success, account has MFA (§12)
        API->>R: SET tb:mfa-pending:<hash> (5 min); failure count NOT reset
        API-->>SPA: 200 {mfaToken, tokenType: "mfa_pending", expiresIn: 300}<br/>(no cookie, no access token)
    else success
        API->>DB: reset failure count; INSERT refresh token (new family = session)
        API->>API: sign access token (sub, sid)
        API-->>SPA: 200 {accessToken, tokenType, expiresIn}<br/>Set-Cookie: tb_refresh=…
    end
```

- **One error for everything.** Unknown email, wrong password and locked account all get
  `401 invalid-credentials` with the same detail ("…or the account is temporarily
  locked"), so the response never confirms that an account exists or is locked.
- **Timing.** `DaoAuthenticationProvider` compares against a dummy hash for unknown users.
  The lock check runs *after* the password check (Spring's default runs it before, which
  would let a locked account answer faster). On top of that, every login is padded to the
  same minimum duration (`teamboard.auth.minimum-response-time`, ADR-0010).
- **Lockout** (`teamboard.auth.lockout`): 5 consecutive failures lock the account for
  15 min. Failures are counted under a row lock, so parallel guesses cannot exceed the
  limit. Failures while already locked are not counted, so an attacker cannot extend a
  lock indefinitely. A successful login resets the count; a password reset lifts the lock
  immediately. The owner is emailed when the account locks.
- **Hash upgrades.** Hashes are stored as `{argon2}…` behind `DelegatingPasswordEncoder`.
  When a stored hash uses weaker parameters (or a future algorithm), it is re-encoded
  transparently at the next successful login.

## 4. Refresh-token rotation and reuse detection (ADR-0007)

```mermaid
sequenceDiagram
    autonumber
    participant SPA as Legitimate SPA
    participant X as Attacker (stole R1)
    participant API as Backend
    participant DB as PostgreSQL
    participant R as Redis
    Note over SPA,API: login issued R1 in family F (sid = F)
    SPA->>API: GET /api/auth/csrf
    API-->>SPA: {token} + XSRF-TOKEN cookie
    SPA->>API: POST /api/auth/refresh<br/>Origin, X-XSRF-TOKEN, cookie tb_refresh=R1
    API->>DB: SELECT R1 FOR UPDATE: valid
    API->>DB: INSERT R2 (family F); R1.revoked_at = now, R1.replaced_by = R2
    API-->>SPA: new access token + Set-Cookie R2
    X->>API: POST /api/auth/refresh with R1
    API->>DB: R1 is revoked AND has a successor → reuse!
    API->>DB: revoke every token of family F
    API->>R: SET tb:revoked-sid:F (TTL = access-token lifetime)
    API->>API: SECURITY_TOKEN_REUSE event (WARN in the security log)
    API-->>X: 401 invalid-refresh-token
    SPA->>API: next API call with its access token (sid F)
    API-->>SPA: 401: the session is dead, user signs in again
```

- Each refresh issues a new token in the same family and revokes the presented one.
- Presenting a token that was already rotated means two parties hold it. We cannot tell
  which is legitimate, so the whole session dies: database tokens *and* outstanding access
  tokens (via the `sid` deny-list).
- The row lock serialises two concurrent refreshes with the same token, so a race is
  treated as reuse rather than producing two valid successors. The SPA must therefore
  refresh **single-flight**, and it does (§17, ADR-0024).
- Lifetimes: each token lives 7 days (sliding), capped at 30 days after the login
  (`max-session-lifetime`). After that the user must sign in again however active they are.
- A token revoked by logout (no successor) simply answers 401, without reuse handling.

### CSRF on the refresh endpoint (ADR-0009)

The refresh cookie is an ambient credential, so `POST /api/auth/refresh` is protected in
three layers:

1. `SameSite=Strict` on the cookie.
2. **Origin check** (`OriginVerificationFilter`): the `Origin` header must be present and
   on the allow-list. Spring's CORS filter already rejects foreign origins on cross-origin
   requests; the origin check also covers a missing `Origin` and same-origin deployments.
3. **Double-submit CSRF token** (`CookieCsrfTokenRepository`): the `X-XSRF-TOKEN` header
   must match the `XSRF-TOKEN` cookie (`HttpOnly; Secure; SameSite=Strict;
   Path=/api/auth`). The SPA gets the value from the body of `GET /api/auth/csrf`, which
   only allowed origins can read (CORS).

The other `/api/auth/**` endpoints carry their own credential in the body (password, link
token), so they need no CSRF token. A *present* but untrusted `Origin` is still rejected
there, which blocks login CSRF.

## 5. Sessions and logout

A **session** is a refresh-token family; its id is the `sid` claim.

| Endpoint | Effect |
|----------|--------|
| `GET /api/sessions` | Active sessions (IP and user agent of the last login/refresh, signed-in and last-active times), the current one flagged; paginated, most recent first |
| `DELETE /api/sessions/{id}` | Ends one of *your* sessions. Someone else's id answers 404, like an unknown one |
| `DELETE /api/sessions/current` | Logout: ends this session, clears the refresh cookie |
| `DELETE /api/sessions` | Logout on all devices |

```mermaid
sequenceDiagram
    autonumber
    participant SPA
    participant API as Backend
    participant DB as PostgreSQL
    participant R as Redis
    SPA->>API: DELETE /api/sessions/current<br/>Authorization: Bearer (sid = F)
    API->>DB: revoke all tokens of family F
    API->>R: SET tb:revoked-sid:F, TTL 15 min + skew
    API-->>SPA: 204, Set-Cookie: tb_refresh=; Max-Age=0
    SPA->>API: any call with the old access token
    API->>R: sid F revoked?
    API-->>SPA: 401
```

Logout is authenticated with the access token (the refresh cookie is path-scoped to
`/api/auth/refresh` and never reaches `/api/sessions`). If the in-memory access token was
lost (page reload), the SPA refreshes first, then logs out.

## 6. Password reset

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant SPA
    participant API as Backend
    participant DB as PostgreSQL
    participant R as Redis
    participant M as Mail (async)
    U->>SPA: "forgot password", email
    SPA->>API: POST /api/auth/password/forgot {email}
    Note over API: rate limit, then response-time floor
    opt email has an account
        API->>DB: supersede old reset tokens; INSERT token hash (30 min)
        API-->>M: after commit: /reset-password#token=…
    end
    API-->>SPA: 202 (identical either way)
    U->>SPA: opens link, chooses new password
    SPA->>API: POST /api/auth/password/reset {token, newPassword}
    API->>DB: consume token (FOR UPDATE, single use, type, expiry)
    API->>API: password policy (failure rolls back: link stays usable)
    API->>DB: new Argon2 hash, failures cleared, lock lifted, email verified
    API->>DB: revoke ALL refresh tokens of the user
    API->>R: deny-list every revoked sid
    API-->>M: "Your password was changed"
    API-->>SPA: 204
```

## 7. Rate limiting (ADR-0011)

Bucket4j token buckets in Redis, shared by all instances. Limits are in
`teamboard.rate-limit.policies`; startup fails if a policy has no limit.

| Policy | Default | Key | Applied by |
|--------|---------|-----|------------|
| `login-per-ip` | 20 / min | client IP | `@RateLimited` interceptor |
| `login-per-account` | 10 / 15 min | normalised email | `LoginService` |
| `signup-per-ip` / `-per-account` | 10 / h, 3 / h | IP, email | interceptor, `SignupService` |
| `password-reset-per-ip` / `-per-account` | 10 / 15 min, 3 / h | IP, email | interceptor, `PasswordResetRequestService` |
| `email-verification-per-ip` / `-per-account` | 20 / 15 min, 3 / h | IP, email | interceptor, resend service |
| `refresh-per-ip` | 60 / min | IP | interceptor |
| `reauthentication-per-account` | 5 / 15 min | user id | `ReauthenticationService` |
| `invitation-per-user` | 30 / h | inviting user id | `InvitationService` (each invitation emails an arbitrary address) |
| `mfa-per-ip` / `-per-account` | 20 / 15 min, 10 / 15 min | IP, user id | interceptor, `MfaLoginService` |
| `oauth-flow-per-ip` | 30 / 15 min | IP | `RateLimitFilter` on `/oauth2/authorization/*` and the callback |
| `oauth-exchange-per-ip` | 30 / 15 min | IP | interceptor |
| `oauth-link-per-ip` / `-per-account` | 20 / 15 min, 5 / 15 min | IP, user id | interceptor, `OAuthLinkService` |
| `email-change-per-user` | 3 / h | user id | `EmailChangeService` |

- IP-limited responses carry `RateLimit-Limit`, `RateLimit-Remaining` and `RateLimit-Reset`
  (seconds). A rejection is `429 rate-limited` with `Retry-After`.
- Per-account limits apply to unknown emails too, so they reveal nothing.
- Redis keys hold a SHA-256 of the IP or email, never the value itself.
- The client IP is `request.getRemoteAddr()`. Behind a proxy, the `prod` profile's
  `forward-headers-strategy: native` resolves it from trusted proxies only; raw
  `X-Forwarded-For` is never parsed by application code.
- If Redis is down, rate-limited endpoints fail (500) instead of running unprotected.

## 8. Signing keys and rotation

Keys are RSA-3072 PEM files in `teamboard.jwt.key-directory`, named by key id (ADR-0006):
`<kid>.private.pem` (only for the active key) and `<kid>.public.pem` (for every trusted
key). Locally, `make keys` creates them in `.secrets/jwt/`.

**Rotation** (`make rotate-keys`, or by hand in production):

1. Generate a new key pair `K2` in the key directory.
2. Set `TEAMBOARD_JWT_ACTIVE_KEY_ID=K2` and `TEAMBOARD_JWT_PREVIOUS_KEY_IDS=K1`. Delete
   `K1.private.pem`.
3. Restart / roll out. New tokens are signed with `K2`; tokens signed with `K1` keep
   verifying until they expire (≤ 15 min).
4. After one access-token lifetime, remove `K1` from `PREVIOUS_KEY_IDS` and delete
   `K1.public.pem`.

Refresh tokens are opaque and unaffected by key rotation. To invalidate every access token
immediately (key compromise), skip step 3's overlap: do not list `K1` as previous at all.
Every user then has to refresh once, which works because refresh tokens are not JWTs.

## 9. Enumeration defences (ADR-0010)

| Endpoint | Existing account | Unknown account | Same status, body and timing? |
|----------|------------------|-----------------|-------------------------------|
| signup | 202, owner gets a notice email | 202, verification email | yes (Argon2 on both paths + floor) |
| login (wrong password) | 401 invalid-credentials | 401 invalid-credentials | yes (dummy hash + floor) |
| login (locked) | 401 invalid-credentials | – | yes |
| resend verification | 202 | 202 | yes (floor) |
| forgot password | 202 + email | 202, no email | yes (floor) |

Emails are sent asynchronously after commit, so SMTP latency never shows up in response
times. The floor (`minimum-response-time`, default 400 ms) must exceed the slowest path
on the production hardware. Argon2 (m = 19 MiB, t = 2) dominates.

## 10. Password policy

- At least 12 characters (`teamboard.auth.password.min-length`, cannot be set lower), at
  most 128 (a longer input is a denial-of-service lever against Argon2). Unicode code
  points are counted.
- Not on the bundled block-list `security/common-passwords.txt`: about 30,000 known-breached
  passwords of 12+ characters from SecLists (MIT), compared case-insensitively. Shorter
  entries are omitted because the length rule already rejects them.
- Must not contain the email address, or its local part if that has 4+ characters.
- No composition rules (NIST SP 800-63B).

To regenerate the block-list, take SecLists'
`Passwords/Common-Credentials/100k-most-used-passwords-NCSC.txt` and `Pwdb_top-1000000.txt`,
keep entries of 12–128 printable characters, lower-case them, de-duplicate, and keep the
header comment.

## 11. Re-authentication (sudo mode, ADR-0017)

Sensitive actions carry `@RequiresRecentAuth` next to their permission check. They need the
**current session** to have proved its credentials within the last 10 minutes
(`teamboard.recent-auth.window`, bounded to 1–30 min). `reauthenticate` takes
`{password?, code?}` and requires **every factor the account has** (ADR-0020): the password if
there is one, plus a TOTP or backup code if MFA is on. An OAuth-only account without MFA
re-enters sudo mode by signing in through its provider again.

```mermaid
sequenceDiagram
    participant SPA
    participant API
    participant R as Redis
    SPA->>API: POST /api/orgs/{orgId}/ownership-transfer
    API->>API: @RequirePermission(ORG_TRANSFER_OWNERSHIP) (404 / 403 first)
    API->>R: GET tb:recent-auth:<sid>
    R-->>API: missing or older than 10 min
    API-->>SPA: 403 reauthentication-required
    SPA->>API: POST /api/sessions/current/reauthenticate {password}
    API->>API: rate limit (user) · Argon2 check · failures count towards lockout
    API->>R: SET tb:recent-auth:<sid> = now, TTL 10 min
    API-->>SPA: 204
    SPA->>API: retry the transfer
    API-->>SPA: 200
```

- **What counts:** a completed sign-in (password, second factor or OAuth; for its new session)
  and `reauthenticate`. A token refresh does not: it proves possession of the cookie, not
  knowledge of a credential.
- **Per session:** re-authenticating on a laptop unlocks nothing on a phone.
- **No password or code oracle:** the endpoint is rate-limited per user, and wrong passwords
  and codes count towards the 5-failure lockout exactly like failed logins.
- **403, not 401:** `reauthentication-required` and `reauthentication-failed` leave the
  session alone, so the SPA's 401 → refresh logic is never triggered.
- **Fail closed:** if Redis cannot be read, nothing counts as recent.
- **Applied to:** ownership transfer, org deletion, password change, email change, MFA
  enrollment/confirmation/backup-code regeneration/disable, OAuth unlinking, API-key creation
  and starting an impersonation.
- **Never for impersonators or API keys:** an impersonation token gets
  `403 not-allowed-while-impersonating`; an API key gets 403.

## 12. TOTP MFA (ADR-0019)

```mermaid
sequenceDiagram
    autonumber
    participant SPA
    participant API
    participant R as Redis
    participant DB as PostgreSQL
    SPA->>API: POST /api/auth/login {email, password}
    API-->>SPA: 200 {mfaToken, tokenType: "mfa_pending"}
    SPA->>API: POST /api/auth/mfa/verify {mfaToken, code}
    API->>R: rate limit (IP, account); GET tb:mfa-pending:<hash>
    API->>DB: SELECT user FOR UPDATE; locked? → refuse
    alt 6 digits: TOTP step in [now−1, now+1] and > last used step
        API->>DB: mfa_last_used_step = step; failure count = 0
    else backup code
        API->>DB: UPDATE mfa_backup_codes SET used_at WHERE hash AND used_at IS NULL
    else wrong
        API->>DB: failed_login_count++ (shared with passwords; 5 → locked 15 min)
        API-->>SPA: 401 invalid-mfa-code (token still usable)
    end
    API->>R: DEL tb:mfa-pending:<hash> (single use)
    API-->>SPA: 200 {accessToken, …} + Set-Cookie: tb_refresh
```

- **Algorithm:** RFC 6238, HMAC-SHA1, 30 s, 6 digits, ±1 step; implemented in `Totp` and
  pinned to the RFC test vectors.
- **Replay:** a code for the last used step, or any earlier one, is refused; the check runs
  under the user's row lock.
- **`mfa_pending` is not a JWT:** opaque, 5 minutes, single use, valid only at
  `/api/auth/mfa/verify`. On any `/api/**` endpoint it is rejected with 401 (tested).
- **Failure count:** cleared only when the second factor succeeds, never after the password
  alone, so knowing the password does not give unlimited code guesses.
- **Enrollment** (all in sudo mode): `POST /api/users/me/mfa/enrollment` returns the secret
  and an `otpauth://` URI (the SPA draws the QR code); `POST …/enrollment/confirm {code}`
  enables MFA, returns 10 backup codes once and **ends every other session**.
  `POST …/backup-codes` regenerates; `DELETE /api/users/me/mfa` disables and emails the owner.
- **At rest:** the secret is AES-256-GCM encrypted by a JPA `AttributeConverter`
  (`TEAMBOARD_MFA_ENCRYPTION_KEY`); backup codes are SHA-256 hashes.

## 13. OAuth sign-in: Google and GitHub (ADR-0018)

```mermaid
sequenceDiagram
    autonumber
    participant B as Browser / SPA
    participant API as API (chain 3)
    participant P as Provider
    participant R as Redis
    B->>API: GET /oauth2/authorization/google
    API->>R: store request (state, PKCE verifier, nonce) under hash(binding)
    API-->>B: 302 to provider (state, code_challenge S256, nonce)<br/>Set-Cookie: tb_oauth_request=binding (HttpOnly, Lax)
    B->>P: sign in, consent
    P-->>B: 302 /login/oauth2/code/google?code&state
    B->>API: callback + tb_oauth_request cookie
    API->>R: GETDEL request; check state
    API->>P: token request (code + code_verifier); verify ID token (iss, aud, exp, nonce, sig)
    API->>API: extractor → OAuthIdentity; resolve account
    API->>R: SET tb:oauth-handoff:<hash> (60 s) {userId | pending link, hash(binding2)}
    API-->>B: 302 {frontend}/oauth/callback?code=…<br/>Set-Cookie: tb_oauth_handoff=binding2 (HttpOnly, Strict)
    B->>API: POST /api/auth/oauth/exchange {code} + cookie + Origin + CSRF
    API->>R: GETDEL handoff; compare binding hash
    API-->>B: tokens | {mfaToken} | {linkToken, provider}
```

- **No token in any URL.** The SPA gets a 60-second, single-use code that works only together
  with the HttpOnly cookie set in the same browser; the session starts at the exchange.
- **Login CSRF:** the authorization request is bound to the browser that started it; a
  callback without that cookie fails (`?error=oauth-failed`).
- **Account resolution:** a linked provider account signs in; otherwise the provider must
  have **verified** the email (Google `email_verified`; GitHub's verified primary address
  from `/user/emails`), or `?error=oauth-email-not-verified`. An existing account with that
  email requires `POST /api/auth/oauth/link {linkToken, password}`; it is never linked
  silently. Otherwise a new, password-less account is created with the verified email.
- **MFA still applies:** an MFA account gets `mfaToken` from the exchange (and from linking).
- **Provider tokens are discarded** after the callback; TeamBoard never calls the provider
  again.
- **Managing links:** `GET /api/users/me/oauth-accounts`; `DELETE …/{provider}` (sudo mode)
  is refused when it is the last way to sign in.
- **Without configuration** OAuth is off: `GET /api/auth/oauth/providers` returns `[]`.

## 14. Changing the password and the email address (ADR-0020)

- `PUT /api/users/me/password {newPassword}` (sudo mode): policy check, other sessions end,
  outstanding reset links die, the owner is emailed. Works for OAuth-only accounts too (first
  password).
- `POST /api/users/me/email-change {newEmail}` (sudo mode) → always `202`. A free address
  gets a 1-hour confirmation link; a taken one gets a notice instead (no enumeration).
- `POST /api/auth/email-change/confirm {token}` (public; the link may open elsewhere)
  switches the address (verified), invalidates every outstanding emailed link, and emails the
  **old** address with the new one masked.

## 15. API keys (ADR-0021)

Machine credentials for one org: `X-API-Key: tb_live_<prefix>_<secret>` in the `/api/**` chain,
next to the JWT resource server. `ApiKeyAuthenticationFilter` runs before the bearer-token filter.

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant F as ApiKeyAuthenticationFilter
    participant A as ApiKeyAuthenticator
    participant DB as PostgreSQL
    participant M as @RequirePermission
    C->>F: X-API-Key: tb_live_<prefix>_<secret>
    F->>F: Authorization header too? → 401
    F->>A: authenticate(presented)
    A->>A: parse strictly (else 401)
    A->>DB: api_key_org_id(prefix)  (SECURITY DEFINER)
    DB-->>A: org id of a usable key, or nothing (→ 401)
    A->>DB: [tenant = org] load key by prefix under RLS
    A->>A: constant-time SHA-256 match, not revoked/expired,<br/>creator still a member (else 401)
    A->>DB: last_used_at (at most once a minute)
    A-->>F: ApiKeyPrincipal(keyId, orgId, createdBy, scopes)
    F->>M: request continues, authenticated
    M->>M: path org = key's org? (else 404)<br/>role(createdBy) ∩ scopes ∋ permission? (else 403)
```

- **Format:** 60-bit prefix (lookup handle, stored in clear) plus a 256-bit secret. Only the
  SHA-256 of the whole key is stored. The value is shown once, at creation (`apikey:manage` +
  sudo mode).
- **Failures:** every one of them gives the same `401 unauthenticated`.
- **Principal:** an `ApiKeyAuthenticationToken` whose name is `api-key:<id>`, never a user id. So
  the RLS user setting stays empty, and `@RequireUser` endpoints refuse the key (403).

## 16. Impersonation tokens (ADR-0022)

A super-admin in sudo mode calls `POST /api/admin/users/{userId}/impersonation {reason}` and
receives an access token for the user:

| Claim | Value |
|-------|-------|
| header | RS256, active `kid`, `typ: at+jwt` (the same key and validation as any access token) |
| `sub` | the impersonated user |
| `sid` | a fresh impersonation id (deny-listed when the impersonation ends) |
| `act` | `{"sub": <super-admin>, "sid": <super-admin's session>}` (RFC 8693) |
| `exp` | at most 30 minutes after `iat` (`teamboard.impersonation.ttl`); no refresh token |

- **Extra validation** (`ImpersonatorSessionValidator`): `act` must be well formed, must name
  someone other than `sub`, and the super-admin's session must not be revoked.
- **Ending it:** signing the super-admin out ends every impersonation started from that session.
  `DELETE /api/impersonation/current` ends this one.
- **Deny-list retention:** revoked session ids now stay in the deny-list for 60 minutes (the
  longest any token may live), not just the access-token TTL.
- **The SPA** keeps the impersonation token in memory next to (not instead of) the super-admin's
  own session, shows a banner from `GET /api/impersonation/current`, and drops the token on
  expiry or exit.

## 17. In the browser (ADR-0024)

- **Access tokens** live in JavaScript memory only (`tokenStore`). Nothing goes to
  localStorage, sessionStorage or a readable cookie; an ESLint rule and a test enforce this.
- **Silent refresh:** on app load, 60 seconds before expiry, and on any 401.
  - Each refresh first fetches a CSRF token.
  - Refreshes are single-flight, so concurrent 401s cause exactly one refresh. A parallel second
    refresh would look like token reuse and revoke the session.
  - A failed refresh sends the user to sign-in and brings them back afterwards.
- **One origin:** the SPA and the API share one origin (Vite proxy in development, nginx in
  Docker). The refresh and OAuth cookies are therefore first-party, and the OAuth callback URL is
  the SPA's origin.
- **Secrets passed between pages or links** never stay in a URL:
  - the `mfa_pending` token moves between pages in router memory;
  - emailed `#token=` links and the OAuth `?code=` are stripped from the address bar once read.
- **Sudo mode:** a `403 reauthentication-required` opens a password/code dialog, and the action
  is retried once.
- **Impersonation tokens** are held next to the super-admin's own session and are never refreshed.
  A persistent banner shows who is impersonating whom and until when.
