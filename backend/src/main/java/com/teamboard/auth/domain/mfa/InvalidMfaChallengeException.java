package com.teamboard.auth.domain.mfa;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The {@code mfa_pending} token is unknown, expired or already used: the sign-in must restart. */
public class InvalidMfaChallengeException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidMfaChallengeException() {
    super(
        "invalid-mfa-challenge",
        ErrorCategory.UNAUTHENTICATED,
        "The sign-in attempt is unknown or has expired. Sign in again.");
  }
}
