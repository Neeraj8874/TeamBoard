package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The refresh token is missing, unknown, expired, revoked or reused. The client must log in. */
public class InvalidRefreshTokenException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidRefreshTokenException() {
    super(
        "invalid-refresh-token",
        ErrorCategory.UNAUTHENTICATED,
        "The session has ended. Please sign in again.");
  }
}
