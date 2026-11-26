# ADR-0024: SPA session handling and the same-origin proxy

- Status: Accepted
- Date: 2026-11-25

## Context
The spec asks the SPA to:

- keep the access token **in memory only**;
- refresh silently via the HttpOnly cookie, both on app load and before expiry;
- handle a 401 with **one** refresh (single-flight), retry once, and otherwise send the user
  to sign-in;
- generate API types from the OpenAPI spec, with no hand-written duplicate DTOs.

The backend's refresh cookie is `SameSite=Strict` with `Path=/api/auth/refresh`, and the OAuth
handoff cookie must reach `POST /api/auth/oauth/exchange`. Phase 5 added impersonation tokens
that must never be refreshed.

## Decision

### One origin
- The SPA and the API share one origin:
  - in development, Vite proxies `/api`, `/oauth2` and `/login/oauth2` to the backend;
  - in Docker, nginx does the same and serves the built SPA.
- Consequences:
  - Cookies are first-party, CORS never applies, and the CSP can be `connect-src 'self'`.
  - The OAuth callback URL is the SPA origin (`http://localhost:5173/login/oauth2/code/{id}`),
    so the backend's OAuth cookies are set for the origin that later calls the exchange.
- The proxies forward the original `Host`, so the backend builds redirect URIs for that origin.

### Tokens
- `tokenStore` (`shared/auth`) holds two in-memory slots:
  - the user's own session;
  - an impersonation token, which takes precedence while present.
- ESLint forbids `localStorage`, `sessionStorage` and `document.cookie` anywhere in the app,
  and a test proves nothing is written to browser storage.
- **Silent refresh** (`refreshSession`):
  - fetches a fresh CSRF token, then calls `POST /api/auth/refresh`;
  - runs on app start, 60 seconds before expiry (timer), and on a 401;
  - is **single-flight**: every concurrent caller awaits the same promise. The server rotates
    the refresh token, so a parallel second refresh would count as token reuse and revoke the
    whole session.
- **401 handling** (`api()`):
  - With the user's own session: refresh once (shared), retry once. If it still fails, forget
    the session and let `AuthProvider` show sign-in, remembering the page (fragment included,
    for emailed links).
  - With an impersonation token: drop the impersonation and fall back to the super-admin.
    **Never refresh into the admin's identity.**
- Every identity change (sign-in, sign-out, impersonation start or end) **clears the query
  cache**, so data loaded for one identity is never shown to another.

### Other secrets
- The MFA challenge token (`mfa_pending`) is passed between pages in router state (memory),
  never in the URL.
- Emailed `#token=` links are read once and stripped from the address bar.
- The OAuth `?code=` is single-use: it is exchanged once (guarded against StrictMode's double
  effects) and removed from the URL.

### Sudo mode in the UI
- `useSudo()` wraps an action. On `403 reauthentication-required` it shows a dialog asking for
  every factor the account has (password and/or code), calls
  `/api/sessions/current/reauthenticate`, then retries the action once.

### Permission-aware UI
- `usePermissions(orgId)` reads `GET /api/orgs/{orgId}/me/permissions`.
- `<Can permission="…">` and `usePermission()` hide or disable controls. Ownership helpers mirror
  `TaskPolicy` so only possible actions are offered.
- All of this is a convenience; the server decides every request.

### Contract
- `OpenApiContractIT` (backend) compares the live OpenAPI document with
  `frontend/openapi/openapi.json`.
- `npm run check:api` (frontend) compares the generated `schema.d.ts` with that snapshot.
- CI runs both, so the types can never drift from the API.
- Response records are described exactly: every field is required, and `@Nullable` fields are
  typed `T | null`.

### Architecture
- `features/x` may import only `shared/` (ESLint `import/no-restricted-paths`).
- `shared/` imports nothing from features or the app shell; only `app/` composes features into
  routes.

## Consequences
- A reload costs one refresh request. That is the price of never persisting the access token.
- A reload also **ends an impersonation** on the client: the impersonation token is memory-only
  and cannot be refreshed, so the super-admin is back in their own session. The token itself
  stays valid on the server until it expires (at most 30 minutes) unless ended explicitly.
- Deployments must serve the SPA and API from one origin, as the nginx image does. A
  split-origin deployment would need CORS with credentials and `SameSite=None`, which ADR-0009
  rejects.
- Node 20 is required, as the spec says. React Router 7 and Vitest 4 were chosen because the
  React Router 6 and Vitest 2/3 lines have unpatched advisories, and their fixes need Node 20.
