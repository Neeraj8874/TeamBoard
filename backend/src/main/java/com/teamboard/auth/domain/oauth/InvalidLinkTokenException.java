package com.teamboard.auth.domain.oauth;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The pending-link token is unknown, expired or already used. */
public class InvalidLinkTokenException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidLinkTokenException() {
    super(
        "invalid-link-token",
        ErrorCategory.UNAUTHENTICATED,
        "The account link request is invalid or has expired. Sign in again.");
  }
}
