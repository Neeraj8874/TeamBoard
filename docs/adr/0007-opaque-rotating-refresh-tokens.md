# ADR-0007: Opaque, rotating refresh tokens with family reuse detection

- Status: Accepted
- Date: 2026-11-25

## Context
Access tokens are short-lived JWTs (15 min). Users need to stay signed in for days, and a
stolen long-lived credential must be detectable and revocable. The spec requires an opaque
256-bit refresh token, stored hashed, rotated on use, with whole-family revocation on reuse.

## Decision
- Refresh tokens are 32 random bytes (base64url), never JWTs. Only `SHA-256(token)` is
  stored and used for lookup. Plain SHA-256 is enough at 256 bits of entropy; a database
  dump yields nothing usable.
- Tokens from one login form a **family**. The family id is the session id (`sid`) in
  every access token of that session; it equals the id of the family's first token.
- Each refresh locks the presented row (`SELECT … FOR UPDATE`), inserts a successor,
  and marks the presented token `revoked_at` + `replaced_by`.
- A presented token that is revoked **and** has a successor is reuse: the whole family is
  revoked in the database, its `sid` goes on the Redis deny-list (so outstanding access
  tokens die too), and `SECURITY_TOKEN_REUSE` is published. The transaction commits even
  though the request fails (`noRollbackFor`).
- Lifetime: 7 days per token (sliding), capped at 30 days from login
  (`max-session-lifetime`, an addition to the spec's 7 days, so a silently stolen,
  continually refreshed family cannot live forever).
- Delivery: `HttpOnly; Secure; SameSite=Strict; Path=/api/auth/refresh` cookie only, never
  in a response body.
- Phase 1 writes `SECURITY_TOKEN_REUSE` to the security log; the persistent audit log
  (Phase 5) subscribes to the same event.

## Consequences
- Concurrent refreshes with the same token count as reuse. The SPA must refresh
  single-flight (planned in Phase 6). Two tabs share one in-memory refresh flow per tab;
  the second tab's refresh after the first rotates would end the session. The frontend
  will coordinate tabs (BroadcastChannel) to avoid that.
- Sessions are listable and individually revocable (one active token per family).
- An expired-and-purged rotated token presented later is just "unknown", not reuse; by
  then it could not be used anyway.
