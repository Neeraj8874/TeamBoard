# ADR-0008: Access tokens carry identity only; authorization is resolved per request

- Status: Accepted
- Date: 2026-11-25

## Context
Users belong to several orgs with a different role in each, and roles change (promotion,
removal, ownership transfer). A role embedded in a JWT stays valid until the token
expires, and a token would have to carry every org's role.

## Decision
- Access tokens contain `sub`, `sid`, `iss`, `aud`, `iat`, `exp`, `jti`, and nothing
  about permissions. The JWT authentication converter grants **no authorities**.
- Phase 2 resolves the caller's membership for the `{orgId}` in the path from the
  database on every request (cached in Redis, evicted on any role change).
- The `typ` header (`at+jwt`) distinguishes access tokens from other JWTs we may sign
  (`mfa_pending` in Phase 4), so a token minted for one purpose cannot be used for another.

## Consequences
- Role changes and removals take effect on the next request, not after token expiry.
- Every org-scoped request costs a cache lookup (and a DB query on a miss).
- Tokens stay small and reveal nothing about the user's orgs to whoever holds them.
