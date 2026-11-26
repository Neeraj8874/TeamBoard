package com.teamboard.apikey.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** A requested scope is unknown or may never be given to an API key. */
public class InvalidApiKeyScopeException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidApiKeyScopeException() {
    super(
        "invalid-api-key-scope",
        ErrorCategory.INVALID_REQUEST,
        "The requested scopes are not valid for an API key.");
  }
}
