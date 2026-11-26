package com.teamboard.auth.domain.oauth;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The provider gave no verified email, so the sign-in can neither create nor link an account. */
public class OAuthEmailNotVerifiedException extends DomainException {

  private static final long serialVersionUID = 1L;

  public OAuthEmailNotVerifiedException() {
    super(
        "oauth-email-not-verified",
        ErrorCategory.FORBIDDEN,
        "The provider did not confirm an email address for this account.");
  }
}
