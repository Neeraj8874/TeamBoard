# ADR-0011: Rate limiting with Bucket4j on Redis; per-IP in an interceptor, per-account in services

- Status: Accepted
- Date: 2026-11-25

## Context
The spec requires per-IP and per-account limits on login, signup, reset (and MFA) with
`RateLimit-*` / `Retry-After` headers, shared across instances.

## Decision
- Bucket4j token buckets (greedy refill) stored in Redis through a dedicated Lettuce
  `byte[]` client built from `spring.data.redis.*`. Buckets expire after refilling.
- Per-IP limits: `@RateLimited(policy)` on controller methods, enforced by a
  `HandlerInterceptor` before argument binding, so floods never reach Argon2. It writes
  `RateLimit-Limit/Remaining/Reset` on every limited response.
- Per-account limits: enforced in the application service once the email is known
  (`RateLimiter.enforce`), with the normalised email as the key, whether or not the
  account exists.
- Every policy needs a limit in `teamboard.rate-limit.policies`; startup fails otherwise.
- Redis keys contain `SHA-256(key)`, never IPs or emails.
- Fail closed: if Redis is unreachable, rate-limited endpoints error rather than run
  unprotected. The access-token deny-list also fails closed.
- Account lockout (5 failures / 15 min) is separate and lives in the `users` table
  (`failed_login_count`, `locked_until`), as in the spec's domain model. It is durable
  across Redis restarts.

## Consequences
- Redis is a hard dependency of authentication.
- Behind proxies, correct client IPs depend on `forward-headers-strategy: native`
  (trusted proxies only); application code never parses `X-Forwarded-For`.
- Greedy refill smooths limits: a burst of `capacity` requests is allowed, then requests
  trickle through at `capacity / period`.
