# ADR-0022: Super-admin and impersonation

- Status: Accepted
- Date: 2026-11-25

## Context
The spec has `users.is_super_admin` and says a platform super-admin can impersonate a user, but
only:

- with a reason;
- for at most 30 minutes;
- with a special JWT carrying an RFC 8693 `act` claim;
- with a visible banner;
- with no access to security-settings endpoints;
- with every action audit-logged with `impersonator_id`.

Actuator endpoints other than `health` and `info` must require the super-admin role.

## Decision

### Who is a super-admin
- The flag lives in `users.is_super_admin`. It is **never in a token** and is read from the
  database on every super-admin check, so revoking it takes effect immediately.
- The runtime database role **cannot write the column**: `INSERT` and `UPDATE` on `users` are
  granted per column, excluding it (V6). The application cannot make anyone super-admin, whatever
  the bug; granting it is a DBA action (DEPLOYMENT.md).
- `@RequireSuperAdmin` (method security) and the Actuator chain use the same
  `SuperAdminAuthorizationManager`. It grants only a user signed in **as themselves**: never an
  impersonation token, never an API key.
- An ArchUnit rule requires `@RequireSuperAdmin` on every method of a controller mapped under
  `/api/admin`.

### Starting an impersonation
`POST /api/admin/users/{userId}/impersonation {reason}` requires:

- super-admin;
- sudo mode;
- a reason of 10–500 characters.

The target must be a live account that is neither the super-admin themselves nor another
super-admin. Impersonating another super-admin would bypass that admin's own credentials and MFA.

### The token
- An ordinary RS256 access token (`typ: at+jwt`, same issuer, audience and keys) with:
  - `sub` = the impersonated user;
  - `sid` = a fresh impersonation id;
  - `act` = `{"sub": <super-admin>, "sid": <super-admin's session>}`;
  - `exp` ≤ 30 minutes (`teamboard.impersonation.ttl`, validated ≤ 30m).
- It is **not refreshable**: a longer look needs a new start and a new reason.
- The validator requires a well-formed `act` naming someone other than `sub`, and a **live
  super-admin session**. Signing the super-admin out ends every impersonation started from that
  session.
- `DELETE /api/impersonation/current` (called with the impersonation token) adds its `sid` to the
  deny-list and ends it immediately.
- The deny-list now keeps entries for the longest token lifetime (60 minutes, the cap in
  `JwtProperties`) rather than the access-token TTL. Otherwise a revoked impersonation, which can
  live up to 30 minutes, could become valid again once the deny-list entry expired.
- No server-side impersonation table: the token is self-contained and the audit log is the
  record.

### What the impersonator can do
- Everything the user can do in their orgs: the permission check resolves the user's role as
  usual.
- **Blocked with `403 not-allowed-while-impersonating`:**
  - controllers or methods marked `@NotWhileImpersonating`: sessions, MFA, password, email change,
    linked providers, API keys, invitation acceptance, the admin API and the platform audit log;
  - every `@RequiresRecentAuth` endpoint (org deletion, ownership transfer). The impersonator
    cannot know the user's password, so they would only ever see a prompt.

  We chose a deny-list of security settings over an allow-list of business endpoints because it is
  what the spec describes. Each new security-relevant controller must add the annotation; the
  "adding an endpoint" checklist in AUTHORIZATION.md says so.
- `GET /api/impersonation/current` tells the SPA who is impersonating whom and until when, for
  the banner.

### Audit
- `IMPERSONATION_STARTED` records the reason and expiry; `IMPERSONATION_ENDED` records an early
  end.
- `IMPERSONATED_REQUEST` is written for **every** request made with the token, reads and denied
  attempts included. It keeps method, path and final status, and never the query string or body.
- Every other audited event during the impersonation (a task deleted, a role changed) carries
  `impersonator_id`, because the audit actor is taken from the security context, not from the
  event.

### Actuator
- `health` and `info` stay public. `metrics` is exposed and requires a super-admin; nothing else
  is exposed (never `env`, `heapdump`, `threaddump`, `loggers` or `shutdown`).

## Consequences
- The super-admin's own sign-in protections (MFA, lockout, sudo mode) are the gate to
  impersonation. Requiring MFA for super-admins is recommended in DEPLOYMENT.md but not enforced.
- Removing someone's super-admin flag does not end impersonations they already started; those
  end within 30 minutes or when their session is revoked.
