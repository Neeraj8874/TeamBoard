package com.teamboard.auth.domain.mfa;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The operation needs an enabled second factor. */
public class MfaNotEnabledException extends DomainException {

  private static final long serialVersionUID = 1L;

  public MfaNotEnabledException() {
    super("mfa-not-enabled", ErrorCategory.CONFLICT, "Two-factor authentication is not enabled.");
  }
}
