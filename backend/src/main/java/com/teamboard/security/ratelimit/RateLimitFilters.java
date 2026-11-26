package com.teamboard.security.ratelimit;

import com.teamboard.common.api.ProblemDetailFactory;
import com.teamboard.common.api.ProblemDetailResponseWriter;
import org.springframework.stereotype.Component;

/**
 * Creates {@link RateLimitFilter}s for specific filter chains. Deliberately not a filter bean:
 * Spring Boot would register a {@code Filter} bean for every request.
 */
@Component
public class RateLimitFilters {

  private final RateLimiter rateLimiter;
  private final ProblemDetailFactory problems;
  private final ProblemDetailResponseWriter writer;

  public RateLimitFilters(
      RateLimiter rateLimiter, ProblemDetailFactory problems, ProblemDetailResponseWriter writer) {
    this.rateLimiter = rateLimiter;
    this.problems = problems;
    this.writer = writer;
  }

  /** A per-IP filter for {@code policy}. */
  public RateLimitFilter perIp(RateLimitPolicy policy) {
    return new RateLimitFilter(rateLimiter, policy, problems, writer);
  }
}
