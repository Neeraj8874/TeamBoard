package com.teamboard.auth.domain.mfa;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** Enrollment was requested for an account that already has a second factor. */
public class MfaAlreadyEnabledException extends DomainException {

  private static final long serialVersionUID = 1L;

  public MfaAlreadyEnabledException() {
    super(
        "mfa-already-enabled",
        ErrorCategory.CONFLICT,
        "Two-factor authentication is already enabled.");
  }
}
