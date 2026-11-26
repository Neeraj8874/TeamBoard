package com.teamboard.security.ratelimit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Token-bucket limits per {@link RateLimitPolicy}.
 *
 * @param policies the limit of every policy; all policies must be present
 */
@Validated
@ConfigurationProperties("teamboard.rate-limit")
public record RateLimitProperties(@NotNull Map<RateLimitPolicy, @Valid @NotNull Limit> policies) {

  public RateLimitProperties {
    policies = policies == null ? Map.of() : Map.copyOf(policies);
  }

  @AssertTrue(message = "every RateLimitPolicy must have a configured limit")
  public boolean isEveryPolicyConfigured() {
    return Arrays.stream(RateLimitPolicy.values()).allMatch(policies::containsKey);
  }

  /** The limit for {@code policy}. */
  public Limit limitFor(RateLimitPolicy policy) {
    return policies.get(policy);
  }

  /**
   * At most {@code capacity} requests per {@code period}, refilled continuously.
   *
   * @param capacity bucket size (burst)
   * @param period time to refill the whole bucket
   */
  public record Limit(
      @Min(1) @Max(10_000) long capacity,
      @NotNull @DurationMin(seconds = 1) @DurationMax(days = 1) Duration period) {}
}
