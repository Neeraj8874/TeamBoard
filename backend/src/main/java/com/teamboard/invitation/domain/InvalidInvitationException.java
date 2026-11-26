package com.teamboard.invitation.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The invitation token is unknown, expired, revoked or already used; deliberately one answer. */
public class InvalidInvitationException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidInvitationException() {
    super(
        "invalid-invitation",
        ErrorCategory.INVALID_REQUEST,
        "This invitation is invalid or has expired. Ask for a new one.");
  }
}
