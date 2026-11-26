package com.teamboard.invitation.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** An accepted invitation cannot be revoked; remove the member instead. */
public class InvitationNotPendingException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvitationNotPendingException() {
    super(
        "invitation-not-pending",
        ErrorCategory.CONFLICT,
        "The invitation has already been accepted. Remove the member instead.");
  }
}
