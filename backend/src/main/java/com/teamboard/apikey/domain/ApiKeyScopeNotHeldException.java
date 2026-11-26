package com.teamboard.apikey.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** A key may only receive permissions its creator holds in the org. */
public class ApiKeyScopeNotHeldException extends DomainException {

  private static final long serialVersionUID = 1L;

  public ApiKeyScopeNotHeldException() {
    super(
        "api-key-scope-not-held",
        ErrorCategory.FORBIDDEN,
        "You cannot give an API key a permission you do not have.");
  }
}
