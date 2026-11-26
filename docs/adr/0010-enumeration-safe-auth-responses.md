# ADR-0010: Enumeration-safe responses: identical bodies and a response-time floor

- Status: Accepted
- Date: 2026-11-25

## Context
The spec forbids revealing whether an email has an account, "and equalise response timing
too". Identical bodies are easy. Identical timing is not: a new signup inserts rows, a
forgot-password request for a real account creates a token, and a failed login for a real
account updates the lockout counter.

## Decision
- Signup, resend-verification and forgot-password always answer `202` with an empty body.
  Login failures (unknown email, wrong password, locked) answer the same `401
  invalid-credentials` problem.
- Signup hashes the password with Argon2 on both paths. Login relies on
  `DaoAuthenticationProvider`'s dummy-hash comparison for unknown users, and the lock check
  is moved after the password check.
- Those four operations are padded to a fixed floor (`ResponseTimeEqualizer`,
  `teamboard.auth.minimum-response-time`, default 400 ms, max 5 s). The wait happens
  outside any transaction and, with virtual threads, holds no platform thread.
- Emails are sent asynchronously after commit, so SMTP latency is invisible.
- Signup for an existing address sends the owner a notice instead of failing.

## Consequences
- Each of these endpoints takes at least the floor duration, which is negligible for
  humans. The floor must exceed the slowest path on production hardware; operators raise
  it if Argon2 is slower there.
- Policy and rate-limit rejections happen before the floor. Their outcome does not depend
  on whether the account exists, so they leak nothing.
- Residual risk: under extreme load a path can exceed the floor. Per-IP and per-account
  rate limits bound how many samples an attacker can collect.
