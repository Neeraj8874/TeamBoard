package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * Confirming an email change whose address was registered by someone else meanwhile. Only the
 * holder of the emailed link sees this, and they control that mailbox.
 */
public class EmailAlreadyInUseException extends DomainException {

  private static final long serialVersionUID = 1L;

  public EmailAlreadyInUseException() {
    super("email-in-use", ErrorCategory.CONFLICT, "Another account now uses this email address.");
  }
}
