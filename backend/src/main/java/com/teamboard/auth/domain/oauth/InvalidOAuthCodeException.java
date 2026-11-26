package com.teamboard.auth.domain.oauth;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * The one-time OAuth handoff code is unknown, expired, used, or presented without its browser
 * cookie.
 */
public class InvalidOAuthCodeException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidOAuthCodeException() {
    super(
        "invalid-oauth-code",
        ErrorCategory.UNAUTHENTICATED,
        "The sign-in code is invalid or has expired. Sign in again.");
  }
}
