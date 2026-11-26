package com.teamboard.auth.domain.oauth;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The provider account is linked to someone already, or the user already linked this provider. */
public class OAuthAccountAlreadyLinkedException extends DomainException {

  private static final long serialVersionUID = 1L;

  private static final String CODE = "oauth-account-already-linked";
  private static final String MESSAGE =
      "This provider account, or another account of the same provider, is already linked.";

  public OAuthAccountAlreadyLinkedException() {
    super(CODE, ErrorCategory.CONFLICT, MESSAGE);
  }

  /**
   * @param cause the constraint violation (kept for server-side diagnosis only)
   */
  public OAuthAccountAlreadyLinkedException(Throwable cause) {
    super(CODE, ErrorCategory.CONFLICT, MESSAGE, cause);
  }
}
