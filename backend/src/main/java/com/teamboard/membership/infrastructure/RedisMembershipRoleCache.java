package com.teamboard.membership.infrastructure;

import com.teamboard.membership.application.MembershipRoleCache;
import com.teamboard.membership.domain.Role;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** {@link MembershipRoleCache} in Redis: {@code tb:membership:<org>:<user>} → role or NONE. */
@Component
class RedisMembershipRoleCache implements MembershipRoleCache {

  static final String KEY_PREFIX = "tb:membership:";
  static final String NOT_A_MEMBER = "NONE";

  /** Backstop for a missed eviction; short enough that a stale grant cannot outlive a minute. */
  static final Duration TTL = Duration.ofSeconds(60);

  private final StringRedisTemplate redis;

  RedisMembershipRoleCache(StringRedisTemplate redis) {
    this.redis = redis;
  }

  @Override
  public Optional<Optional<Role>> get(UUID orgId, UUID userId) {
    String value = redis.opsForValue().get(key(orgId, userId));
    if (value == null) {
      return Optional.empty();
    }
    return Optional.of(
        NOT_A_MEMBER.equals(value) ? Optional.empty() : Optional.of(Role.valueOf(value)));
  }

  @Override
  public void put(UUID orgId, UUID userId, Optional<Role> role) {
    redis.opsForValue().set(key(orgId, userId), role.map(Role::name).orElse(NOT_A_MEMBER), TTL);
  }

  @Override
  public void evict(UUID orgId, UUID userId) {
    redis.delete(key(orgId, userId));
  }

  private static String key(UUID orgId, UUID userId) {
    return KEY_PREFIX + orgId + ':' + userId;
  }
}
