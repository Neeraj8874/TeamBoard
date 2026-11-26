# ADR-0009: Separate filter chains, with CSRF protection only where a cookie authenticates

- Status: Accepted
- Date: 2026-11-25

## Context
The API mixes three styles: public credential endpoints (signup, login, email links), one
cookie-authenticated endpoint (refresh), and bearer-token APIs. One chain would force a
compromise: CSRF tokens on bearer APIs (pointless) or no CSRF on the cookie endpoint
(dangerous).

## Decision
Ordered `SecurityFilterChain` beans (`SecurityChainOrder`):

| Order | Matcher | Authentication | CSRF |
|-------|---------|----------------|------|
| 10 | `/api/auth/**` | none (public endpoints) or the refresh cookie | Origin allow-list + `CookieCsrfTokenRepository` double-submit on the cookie endpoint; an untrusted `Origin` is rejected on every POST |
| 20 | `/api/**` | JWT resource server (API keys in Phase 5) | disabled: no cookie authenticates here |
| 30 | `/oauth2/**`, `/login/oauth2/**` | OAuth2 client *(Phase 4)* | Spring default |
| 40 | actuator | `health`/`info` public, rest denied | disabled |
| 50 | API docs (dev only) | GET public | disabled |
| last | everything | – | `denyAll` |

- Inside `/api/auth/**`, only the listed method + path pairs are `permitAll`; everything
  else is `denyAll`. Paths come from `AuthEndpoints`, shared with the controllers.
- The CSRF cookie is `HttpOnly`. The SPA reads the token from the body of
  `GET /api/auth/csrf`, which only allow-listed origins can read (CORS). This works for
  same-origin and cross-origin SPAs alike.
- CORS: credentials are allowed only on `/api/auth/**`. The bearer API never needs cookies
  cross-origin.

## Consequences
- Every chain applies the same headers and ProblemDetail errors (`StatelessChainDefaults`).
- A new endpoint is denied until it is placed under a chain and given an authorization
  annotation (ArchUnit).
- Clients must fetch a CSRF token before refreshing: one extra request per app load.
