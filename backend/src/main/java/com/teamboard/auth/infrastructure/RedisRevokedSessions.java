package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.RevokedSessions;
import com.teamboard.security.jwt.AccessTokenClaims;
import java.time.Duration;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Revoked session ids in Redis, one key each. Keys expire after the longest lifetime any token can
 * have (plus clock skew): by then every token of the session, including an impersonation token
 * started from it, has expired on its own.
 */
@Component
class RedisRevokedSessions implements RevokedSessions {

  static final String KEY_PREFIX = "tb:revoked-sid:";
  private static final String MARKER = "1";

  private final StringRedisTemplate redis;
  private final Duration retention;

  RedisRevokedSessions(StringRedisTemplate redis) {
    this.redis = redis;
    this.retention =
        AccessTokenClaims.MAX_TOKEN_LIFETIME.plus(AccessTokenClaims.ALLOWED_CLOCK_SKEW);
  }

  @Override
  public void revoke(Collection<UUID> sessionIds) {
    sessionIds.forEach(id -> redis.opsForValue().set(KEY_PREFIX + id, MARKER, retention));
  }

  @Override
  public boolean isRevoked(UUID sessionId) {
    return Boolean.TRUE.equals(redis.hasKey(KEY_PREFIX + sessionId));
  }
}
