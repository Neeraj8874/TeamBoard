package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** An email link token is unknown, expired, already used or of the wrong kind. */
public class InvalidVerificationTokenException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidVerificationTokenException() {
    super(
        "invalid-token",
        ErrorCategory.INVALID_REQUEST,
        "This link is invalid or has expired. Request a new one.");
  }
}
