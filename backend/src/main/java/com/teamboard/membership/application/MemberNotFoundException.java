package com.teamboard.membership.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** No such member in this org (including users who belong only to other orgs). */
public class MemberNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public MemberNotFoundException() {
    super("member-not-found", ErrorCategory.NOT_FOUND, "The member was not found.");
  }
}
