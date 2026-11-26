package com.teamboard.invitation.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The invited or accepting user already belongs to the organization. */
public class AlreadyMemberException extends DomainException {

  private static final long serialVersionUID = 1L;

  public AlreadyMemberException() {
    super(
        "already-member",
        ErrorCategory.CONFLICT,
        "This person is already a member of the organization.");
  }
}
