package com.teamboard.security.ratelimit;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;

/** Writes the IETF {@code RateLimit-*} response headers (draft-ietf-httpapi-ratelimit-headers). */
final class RateLimitHeaders {

  static final String LIMIT = "RateLimit-Limit";
  static final String REMAINING = "RateLimit-Remaining";
  static final String RESET = "RateLimit-Reset";

  private RateLimitHeaders() {}

  static void write(HttpServletResponse response, RateLimitDecision decision) {
    response.setHeader(LIMIT, Long.toString(decision.limit()));
    response.setHeader(REMAINING, Long.toString(decision.remaining()));
    response.setHeader(RESET, Long.toString(ceilSeconds(decision.resetAfter())));
  }

  /** Whole seconds, rounded up, so a client that waits that long is never too early. */
  static long ceilSeconds(Duration duration) {
    long seconds = duration.getSeconds();
    return duration.getNano() > 0 ? seconds + 1 : seconds;
  }
}
