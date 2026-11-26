package com.teamboard.invitation.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** No such invitation in this org (other tenants' ids look the same). */
public class InvitationNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvitationNotFoundException() {
    super("invitation-not-found", ErrorCategory.NOT_FOUND, "The invitation was not found.");
  }
}
