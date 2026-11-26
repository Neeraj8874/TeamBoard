package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * The password given to re-authenticate was wrong, or the account is locked; deliberately one
 * answer. 403 rather than 401: the caller's session is valid, only the sudo check failed.
 */
public class ReauthenticationFailedException extends DomainException {

  private static final long serialVersionUID = 1L;

  private static final String CODE = "reauthentication-failed";
  private static final String MESSAGE =
      "The password is incorrect, or the account is temporarily locked.";

  public ReauthenticationFailedException() {
    super(CODE, ErrorCategory.FORBIDDEN, MESSAGE);
  }

  public ReauthenticationFailedException(Throwable cause) {
    super(CODE, ErrorCategory.FORBIDDEN, MESSAGE, cause);
  }
}
