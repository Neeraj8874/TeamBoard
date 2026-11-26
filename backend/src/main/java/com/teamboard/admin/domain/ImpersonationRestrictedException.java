package com.teamboard.admin.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The caller is impersonating someone, and this endpoint is a security setting. */
public class ImpersonationRestrictedException extends DomainException {

  private static final long serialVersionUID = 1L;

  public ImpersonationRestrictedException() {
    super(
        "not-allowed-while-impersonating",
        ErrorCategory.FORBIDDEN,
        "Security settings cannot be viewed or changed while impersonating a user.");
  }
}
