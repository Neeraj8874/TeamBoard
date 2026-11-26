package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** An email change to the address the account already has. */
public class EmailUnchangedException extends DomainException {

  private static final long serialVersionUID = 1L;

  public EmailUnchangedException() {
    super(
        "email-unchanged",
        ErrorCategory.INVALID_REQUEST,
        "The new email address is the current one.");
  }
}
