package com.teamboard.apikey.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The requested expiry is not in the future. */
public class InvalidApiKeyExpiryException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidApiKeyExpiryException() {
    super(
        "invalid-api-key-expiry",
        ErrorCategory.INVALID_REQUEST,
        "An API key's expiry must be in the future.");
  }
}
