package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * A sensitive action needs a password check within the last few minutes. 403 rather than 401: the
 * access token is fine, and a 401 would send the SPA into its token-refresh path.
 */
public class ReauthenticationRequiredException extends DomainException {

  private static final long serialVersionUID = 1L;

  public ReauthenticationRequiredException() {
    super(
        "reauthentication-required", ErrorCategory.FORBIDDEN, "Confirm your password to continue.");
  }
}
