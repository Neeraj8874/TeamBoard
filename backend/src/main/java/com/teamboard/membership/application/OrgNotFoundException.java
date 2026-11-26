package com.teamboard.membership.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * The organization does not exist <em>or the caller is not a member</em>. Both answer 404 so that
 * org ids cannot be probed (ADR-0012).
 */
public class OrgNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public OrgNotFoundException() {
    super("org-not-found", ErrorCategory.NOT_FOUND, "The organization was not found.");
  }
}
