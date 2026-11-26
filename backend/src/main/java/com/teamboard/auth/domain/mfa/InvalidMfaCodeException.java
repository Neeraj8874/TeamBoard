package com.teamboard.auth.domain.mfa;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * A TOTP or backup code was rejected. At sign-in this is a failed authentication (401) and
 * deliberately does not say whether the account is locked; when confirming an enrollment the user
 * is already signed in, so it is a plain bad request (400).
 */
public final class InvalidMfaCodeException extends DomainException {

  private static final long serialVersionUID = 1L;

  private static final String CODE = "invalid-mfa-code";

  private InvalidMfaCodeException(ErrorCategory category, String message) {
    super(CODE, category, message);
  }

  /** At sign-in (or re-authentication): wrong code, used code or locked account alike. */
  public static InvalidMfaCodeException atSignIn() {
    return new InvalidMfaCodeException(
        ErrorCategory.UNAUTHENTICATED,
        "The code is incorrect or already used, or the account is temporarily locked.");
  }

  /** While confirming an enrollment: the code does not match the new secret. */
  public static InvalidMfaCodeException atEnrollment() {
    return new InvalidMfaCodeException(
        ErrorCategory.INVALID_REQUEST,
        "The code does not match. Check the time on your device and try the next code.");
  }
}
