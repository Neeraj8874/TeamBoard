package com.teamboard.admin.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The current access token is an ordinary sign-in, not an impersonation. */
public class NotImpersonatingException extends DomainException {

  private static final long serialVersionUID = 1L;

  public NotImpersonatingException() {
    super("not-impersonating", ErrorCategory.NOT_FOUND, "No impersonation is in progress.");
  }
}
