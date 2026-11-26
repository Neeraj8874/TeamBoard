# ADR-0018: OAuth sign-in with a one-time code handoff to the SPA

- Status: Accepted
- Date: 2026-11-25

## Context
The spec requires Google and GitHub sign-in via `oauth2Login()` with PKCE, a one-time 60-second
code handed to the SPA (never tokens in URLs), and account linking only with a verified provider
email plus password confirmation. Several details are left open:

- where the pending authorization request lives (the API is otherwise sessionless);
- how the handoff code is protected if the URL leaks;
- what to do with unverified provider emails and with accounts that have no password;
- what is stored from the provider.

## Decision

### Browser flow (filter chain 3, `/oauth2/**`, `/login/oauth2/**`)
- `GET /oauth2/authorization/{provider}` redirects with `state`, PKCE `S256` (for both providers,
  although GitHub and Google are confidential clients) and, for OpenID Connect, a `nonce`.
- **The pending request lives in Redis, not an HTTP session.** It is stored as JSON of strings
  (never Java serialisation) under the SHA-256 of a random 256-bit value. That value is set as
  `tb_oauth_request`: HttpOnly, Secure, `SameSite=Lax` (the provider's redirect back is a
  cross-site navigation), scoped to `/login/oauth2/code`, 10 minutes.
  - Any instance can finish a flow that another instance started.
  - The callback without that cookie finds nothing, which defeats login CSRF.
  - The request is removed atomically (GETDEL) on the callback, so a callback cannot be replayed.
- Provider tokens are **not kept** (`OAuth2AuthorizedClientRepository` that stores nothing):
  TeamBoard never calls a provider on the user's behalf after sign-in.
- The callback is rate-limited per IP (`oauth-flow-per-ip`).

### Identity
- **One `OAuthUserInfoExtractor` per provider** turns provider data into an `OAuthIdentity`. Adding
  a provider means adding its configuration plus one extractor. Their shared contract:
  - The subject is the provider's stable id: Google's `sub`, GitHub's numeric `id`. It is never the
    email and never a login name that can be renamed.
  - `emailVerified` is true only when the provider vouches for the address. Google says so in the
    ID token (`email_verified`). GitHub only does so for the verified *primary* address from
    `/user/emails` (scope `user:email`); its profile `email` field proves nothing.
- Identity values are validated and sanitised in `OAuthIdentity`: lower-cased email, no control
  characters in the name, length caps.

### Resolution (`OAuthSignInService`)
1. A linked provider account signs in as its user.
2. Otherwise a **verified email is mandatory**. Without one, no account is created and nothing is
   linked; the user gets `?error=oauth-email-not-verified`. An unverified address would let
   anyone claim, or squat, someone else's email.
3. If an account has that email: **link required**. Nothing is linked yet.
4. Otherwise a new account: verified email, no password, display name from the provider.

### Handoff to the SPA
- The success handler stores the outcome (user id, or a pending link) behind a one-time code:
  - The code has 256 bits and lives 60 seconds (`teamboard.oauth.handoff-ttl`, at most 60 s) in
    Redis.
  - It also stores the SHA-256 of a second random value, set as `tb_oauth_handoff`: HttpOnly,
    Secure, `SameSite=Strict`, scoped to `/api/auth/oauth/exchange`.
- The browser is redirected to `{frontend}/oauth/callback?code=…`, or `?error=<fixed code>`. The
  URL never carries a token, and never carries text taken from the provider.
- **No session exists until the exchange.** `POST /api/auth/oauth/exchange {code}` needs:
  - the cookie (the code is bound to the browser that completed the flow);
  - the allowed `Origin` and the CSRF token (it is a cookie-authenticated endpoint);
  - the code itself, removed atomically on first use. A code presented with a wrong or missing
    cookie is burnt, not left for another try.
- The exchange answers like a password login:
  - tokens plus the refresh cookie;
  - or `mfaToken` when the account has MFA (OAuth never skips the second factor);
  - or `linkToken` when a link is required.

### Linking is explicit
- `POST /api/auth/oauth/link {linkToken, password}` checks the existing account's password through
  the same `DaoAuthenticationProvider` as login. It has the same defences: a per-account rate
  limit, wrong passwords count towards the lockout, and one generic error.
- With MFA, the link is created only after the second factor too: the pending link travels inside
  the `mfa_pending` challenge.
- Every new link emails the account owner.
- A user has at most one account per provider. A provider account belongs to at most one user
  (unique constraints; a conflict is `409 oauth-account-already-linked`).
- Unlinking requires sudo mode. It is refused (`409 last-sign-in-method`) when it would leave the
  account with no password and no other link.

### Configuration
- `teamboard.oauth.providers.<id>` with `client-id` and `client-secret`. A provider with no client
  id is simply off. With none configured, the chain denies everything and
  `GET /api/auth/oauth/providers` returns `[]`, so the SPA hides the buttons.
- Google and GitHub endpoints come from Spring Security's defaults. Endpoint properties override
  them; the tests use this to point at a local fake provider.
- An enabled provider without an extractor stops the application at startup.

## Consequences
- An OAuth sign-in counts as a fresh authentication for sudo mode: it proves control of the
  provider account just now. That is also how an account without a password or MFA re-enters
  sudo mode (ADR-0020).
- An account created through OAuth that wants to link a second provider with the same email must
  first set a password: linking needs one. It can do so in its settings (sudo via its provider
  sign-in) or with "forgot password".
- The handoff needs Redis like the rest of authentication. If Redis is down, OAuth sign-in fails
  closed.
- The SPA must call `GET /api/auth/csrf` before the exchange, as it does before a refresh.
