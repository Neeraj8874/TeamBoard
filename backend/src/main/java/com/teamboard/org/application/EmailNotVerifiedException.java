package com.teamboard.org.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** Unverified accounts may sign in but not create organizations (spec). */
public class EmailNotVerifiedException extends DomainException {

  private static final long serialVersionUID = 1L;

  public EmailNotVerifiedException() {
    super(
        "email-not-verified",
        ErrorCategory.FORBIDDEN,
        "Verify your email address before creating an organization.");
  }
}
