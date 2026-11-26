# ADR-0017: Sudo mode (re-authentication) arrives with ownership transfer

- Status: Accepted
- Date: 2026-11-25

## Context
The spec lists `@RequiresRecentAuth` under Phase 4, but Phase 3 must ship ownership transfer,
which the spec says requires re-authentication. Shipping the transfer without it, or postponing
the transfer, were both worse than building sudo mode now.

## Decision
- `@RequiresRecentAuth` on a controller method, enforced by a method-security
  `AuthorizationManager` ordered **after** `@PreAuthorize` and `@RequirePermission`. A non-member
  still gets 404 and a member without the permission 403 before anyone is asked for a password.
  ArchUnit requires a real authorization annotation next to it.
- "Recent" means the **current session** (`sid`) proved the password within 10 minutes
  (`teamboard.recent-auth.window`, bounded to 1–30 minutes). It is stored in Redis as
  `tb:recent-auth:<sid>` with that TTL. A password login records it for the new session;
  `POST /api/sessions/current/reauthenticate {password}` records it for the caller's session. A
  token refresh does not count: it proves possession of a cookie, not knowledge of the password.
- Re-authentication has login's defences: a per-account rate limit (5 per 15 minutes), and wrong
  passwords count towards the account lockout. So a stolen access token is not a password oracle.
- Answers are 403, never 401: `reauthentication-required` when the window has passed,
  `reauthentication-failed` for a wrong password or a locked account (deliberately one answer). A
  401 would trigger the SPA's token-refresh path, which cannot help.
- Fails closed: if Redis is unreachable, no session counts as recently authenticated.
- Phase 4 extends the same endpoint to accept a TOTP code for MFA users, and applies the
  annotation to org deletion, password and email changes, MFA disable and API-key creation.

## Consequences
- Re-authenticating on one device does not unlock sensitive actions on another (tested).
- Logging in counts as a fresh authentication, so a user who just signed in can transfer
  ownership without a second prompt for the first 10 minutes.

## Update (Phase 4)
ADR-0020 extends this: re-authentication requires every factor the account has (password and, with
MFA, a code), and more endpoints carry `@RequiresRecentAuth`. An OAuth sign-in counts as a fresh
authentication (ADR-0018).
