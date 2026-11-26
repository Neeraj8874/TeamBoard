package com.teamboard.auth.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** No active session with this id belongs to the caller (another user's session looks the same). */
public class SessionNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public SessionNotFoundException() {
    super("session-not-found", ErrorCategory.NOT_FOUND, "The session was not found.");
  }
}
