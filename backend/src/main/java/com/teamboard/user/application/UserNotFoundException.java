package com.teamboard.user.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The user does not exist or has been deleted. */
public class UserNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public UserNotFoundException() {
    super("user-not-found", ErrorCategory.NOT_FOUND, "The user was not found.");
  }
}
