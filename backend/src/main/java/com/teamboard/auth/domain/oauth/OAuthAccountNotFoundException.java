package com.teamboard.auth.domain.oauth;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The user has no linked account at this provider. */
public class OAuthAccountNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public OAuthAccountNotFoundException() {
    super(
        "oauth-account-not-found",
        ErrorCategory.NOT_FOUND,
        "No account of this provider is linked.");
  }
}
