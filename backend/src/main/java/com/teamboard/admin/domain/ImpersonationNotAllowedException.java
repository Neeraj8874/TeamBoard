package com.teamboard.admin.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The target cannot be impersonated: it is the super-admin themselves, or another super-admin. */
public class ImpersonationNotAllowedException extends DomainException {

  private static final long serialVersionUID = 1L;

  /** Why impersonation was refused; each maps to its own problem type. */
  public enum Reason {
    SELF("cannot-impersonate-self", "You cannot impersonate yourself."),
    SUPER_ADMIN("cannot-impersonate-super-admin", "Super-admins cannot be impersonated.");

    private final String code;
    private final String message;

    Reason(String code, String message) {
      this.code = code;
      this.message = message;
    }
  }

  private final Reason reason;

  public ImpersonationNotAllowedException(Reason reason) {
    super(reason.code, ErrorCategory.FORBIDDEN, reason.message);
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }
}
