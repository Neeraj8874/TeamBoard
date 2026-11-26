package com.teamboard.invitation.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** Unverified accounts may sign in but not accept invitations (spec). */
public class InvitationEmailNotVerifiedException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvitationEmailNotVerifiedException() {
    super(
        "email-not-verified",
        ErrorCategory.FORBIDDEN,
        "Verify your email address before accepting an invitation.");
  }
}
