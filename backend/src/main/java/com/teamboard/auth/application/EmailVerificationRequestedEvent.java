package com.teamboard.auth.application;

import java.time.Duration;

/**
 * A verification link must be emailed. Carries the raw token, which exists nowhere else.
 *
 * @param email recipient
 * @param name greeting name
 * @param token raw single-use token
 * @param validity how long the link works
 */
public record EmailVerificationRequestedEvent(
    String email, String name, String token, Duration validity) {

  @Override
  public String toString() {
    return "EmailVerificationRequestedEvent[email=******, name=******, token=******, validity="
        + validity
        + "]";
  }
}
