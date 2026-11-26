package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.RecentAuthentications;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** {@link RecentAuthentications} in Redis: {@code tb:recent-auth:<sid>} → epoch milliseconds. */
@Component
class RedisRecentAuthentications implements RecentAuthentications {

  static final String KEY_PREFIX = "tb:recent-auth:";

  private final StringRedisTemplate redis;

  RedisRecentAuthentications(StringRedisTemplate redis) {
    this.redis = redis;
  }

  @Override
  public void record(UUID sessionId, Instant at, Duration retention) {
    redis.opsForValue().set(KEY_PREFIX + sessionId, Long.toString(at.toEpochMilli()), retention);
  }

  @Override
  public Optional<Instant> lastAuthenticatedAt(UUID sessionId) {
    return Optional.ofNullable(redis.opsForValue().get(KEY_PREFIX + sessionId))
        .map(millis -> Instant.ofEpochMilli(Long.parseLong(millis)));
  }
}
