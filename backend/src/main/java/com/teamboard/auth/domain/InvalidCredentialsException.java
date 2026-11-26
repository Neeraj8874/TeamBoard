package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * Login failed. One message covers an unknown email, a wrong password and a locked account, so the
 * response never reveals which accounts exist or which are locked.
 */
public class InvalidCredentialsException extends DomainException {

  private static final long serialVersionUID = 1L;

  static final String CODE = "invalid-credentials";
  static final String MESSAGE = "Invalid email or password, or the account is temporarily locked.";

  public InvalidCredentialsException() {
    super(CODE, ErrorCategory.UNAUTHENTICATED, MESSAGE);
  }

  /**
   * @param cause the authentication failure (kept for server-side diagnosis only)
   */
  public InvalidCredentialsException(Throwable cause) {
    super(CODE, ErrorCategory.UNAUTHENTICATED, MESSAGE, cause);
  }
}
