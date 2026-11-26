package com.teamboard.auth.domain.oauth;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** Unlinking would leave the account without any way to sign in. */
public class LastSignInMethodException extends DomainException {

  private static final long serialVersionUID = 1L;

  public LastSignInMethodException() {
    super(
        "last-sign-in-method",
        ErrorCategory.CONFLICT,
        "This is the only way to sign in to the account. Set a password first.");
  }
}
