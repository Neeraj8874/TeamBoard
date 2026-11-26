package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The chosen password violates the password policy. Safe to show: it says nothing about others. */
public class WeakPasswordException extends DomainException {

  private static final long serialVersionUID = 1L;

  public WeakPasswordException(String reason) {
    super("weak-password", ErrorCategory.INVALID_REQUEST, "The password " + reason + ".");
  }
}
