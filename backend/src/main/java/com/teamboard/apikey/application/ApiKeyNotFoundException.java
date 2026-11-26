package com.teamboard.apikey.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** No such key in the caller's org (other orgs' keys are invisible, ADR-0012). */
public class ApiKeyNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public ApiKeyNotFoundException() {
    super("api-key-not-found", ErrorCategory.NOT_FOUND, "The API key does not exist.");
  }
}
