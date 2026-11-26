package com.teamboard.common.domain;

import java.time.Duration;

/**
 * A failure the caller may retry after a known delay (rate limits). The API layer turns {@link
 * #retryAfter()} into a {@code Retry-After} header.
 */
public abstract class RetryLaterException extends DomainException {

  private static final long serialVersionUID = 1L;

  private final Duration retryAfter;

  protected RetryLaterException(String code, String clientSafeMessage, Duration retryAfter) {
    super(code, ErrorCategory.TOO_MANY_REQUESTS, clientSafeMessage);
    this.retryAfter = retryAfter;
  }

  public Duration retryAfter() {
    return retryAfter;
  }
}
