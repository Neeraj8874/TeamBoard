package com.teamboard.user.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The input is not a plausible email address. */
public class InvalidEmailAddressException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidEmailAddressException() {
    super("invalid-email", ErrorCategory.INVALID_REQUEST, "The email address is not valid.");
  }
}
