package com.teamboard.security.ratelimit;

import com.teamboard.common.crypto.TokenHashing;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

/** Bucket4j token buckets stored in Redis, shared by every application instance. */
public class Bucket4jRedisRateLimiter implements RateLimiter {

  static final String KEY_PREFIX = "tb:rl:";

  private final ProxyManager<byte[]> buckets;
  private final RateLimitProperties properties;

  public Bucket4jRedisRateLimiter(ProxyManager<byte[]> buckets, RateLimitProperties properties) {
    this.buckets = buckets;
    this.properties = properties;
  }

  @Override
  public RateLimitDecision consume(RateLimitPolicy policy, String key) {
    RateLimitProperties.Limit limit = properties.limitFor(policy);
    ConsumptionProbe probe =
        buckets
            .builder()
            .build(redisKey(policy, key), () -> configurationOf(limit))
            .tryConsumeAndReturnRemaining(1);
    return new RateLimitDecision(
        probe.isConsumed(),
        limit.capacity(),
        probe.getRemainingTokens(),
        Duration.ofNanos(probe.getNanosToWaitForReset()),
        Duration.ofNanos(probe.getNanosToWaitForRefill()));
  }

  /** The key is hashed: Redis must not become a log of who tried to sign in from where. */
  static byte[] redisKey(RateLimitPolicy policy, String key) {
    String hashed = TokenHashing.sha256Hex(key.toLowerCase(Locale.ROOT));
    return (KEY_PREFIX + policy.name().toLowerCase(Locale.ROOT) + ':' + hashed)
        .getBytes(StandardCharsets.UTF_8);
  }

  private static BucketConfiguration configurationOf(RateLimitProperties.Limit limit) {
    return BucketConfiguration.builder()
        .addLimit(bandwidth ->
            bandwidth.capacity(limit.capacity()).refillGreedy(limit.capacity(), limit.period()))
        .build();
  }
}
