package com.teamboard.auth.domain.mfa;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** A confirmation arrived without an enrollment in progress. */
public class MfaEnrollmentNotStartedException extends DomainException {

  private static final long serialVersionUID = 1L;

  public MfaEnrollmentNotStartedException() {
    super(
        "mfa-enrollment-not-started",
        ErrorCategory.CONFLICT,
        "Start the two-factor enrollment first.");
  }
}
