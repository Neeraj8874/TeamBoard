package com.teamboard.auth.domain.oauth;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The provider account is linked to a user who no longer exists. */
public class OAuthAccountUnavailableException extends DomainException {

  private static final long serialVersionUID = 1L;

  public OAuthAccountUnavailableException() {
    super(
        "oauth-account-unavailable",
        ErrorCategory.FORBIDDEN,
        "The account linked to this provider account is no longer available.");
  }
}
