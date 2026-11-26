package com.teamboard.invitation.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * The signed-in user's email is not the invited one. The message does not say which address was
 * invited: a forwarded link must not reveal it.
 */
public class InvitationEmailMismatchException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvitationEmailMismatchException() {
    super(
        "invitation-email-mismatch",
        ErrorCategory.FORBIDDEN,
        "This invitation was sent to a different email address. Sign in with that address.");
  }
}
