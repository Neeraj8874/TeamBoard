package com.teamboard.support;

import com.teamboard.auth.application.AuthProperties;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimitProperties;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Valid property objects matching application.yml, for unit tests to vary one field at a time. */
public final class PropertyFixtures {

  private PropertyFixtures() {}

  public static AuthProperties.RefreshToken refreshToken(boolean secureCookie) {
    return new AuthProperties.RefreshToken(
        Duration.ofDays(7), Duration.ofDays(30), "tb_refresh", secureCookie);
  }

  public static AuthProperties auth() {
    return auth(refreshToken(true), Duration.ZERO);
  }

  public static AuthProperties auth(AuthProperties.RefreshToken refreshToken) {
    return auth(refreshToken, Duration.ZERO);
  }

  public static AuthProperties auth(
      AuthProperties.RefreshToken refreshToken, Duration minimumResponseTime) {
    return new AuthProperties(
        refreshToken,
        new AuthProperties.Password(12),
        new AuthProperties.Lockout(5, Duration.ofMinutes(15)),
        new AuthProperties.EmailLinks(
            Duration.ofHours(24), Duration.ofMinutes(30), Duration.ofHours(1)),
        minimumResponseTime,
        "0 17 3 * * *");
  }

  /** Every policy with the same limit. */
  public static RateLimitProperties rateLimits(long capacity, Duration period) {
    return new RateLimitProperties(
        Arrays.stream(RateLimitPolicy.values())
            .collect(
                Collectors.toMap(
                    Function.identity(),
                    policy -> new RateLimitProperties.Limit(capacity, period))));
  }

  /** A copy of {@code properties} without {@code policy}. */
  public static RateLimitProperties without(
      RateLimitProperties properties, RateLimitPolicy policy) {
    return new RateLimitProperties(
        properties.policies().entrySet().stream()
            .filter(entry -> entry.getKey() != policy)
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
  }
}
