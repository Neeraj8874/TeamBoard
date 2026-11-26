package com.teamboard.security.ratelimit;

import com.teamboard.common.domain.RetryLaterException;
import java.time.Duration;

/** Too many requests; answered with 429 and {@code Retry-After}. */
public class RateLimitExceededException extends RetryLaterException {

  static final String CODE = "rate-limited";
  static final String MESSAGE = "Too many requests. Try again later.";

  private static final long serialVersionUID = 1L;

  public RateLimitExceededException(Duration retryAfter) {
    super(CODE, MESSAGE, retryAfter);
  }
}
