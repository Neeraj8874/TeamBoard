package com.teamboard.security.ratelimit;

/**
 * Distributed token-bucket rate limiting.
 *
 * <p>Keys are hashed before they reach the store, so Redis never holds IP addresses or emails in
 * clear. When the store is unreachable the check fails with an exception: authentication endpoints
 * fail closed rather than run without brute-force protection.
 */
public interface RateLimiter {

  /** Takes one token from the bucket of {@code policy} for {@code key}. */
  RateLimitDecision consume(RateLimitPolicy policy, String key);

  /**
   * Like {@link #consume}, but rejects the request.
   *
   * @throws RateLimitExceededException when the bucket is empty
   */
  default void enforce(RateLimitPolicy policy, String key) {
    RateLimitDecision decision = consume(policy, key);
    if (!decision.allowed()) {
      throw new RateLimitExceededException(decision.retryAfter());
    }
  }
}
