package com.teamboard.auth.application;

/**
 * Someone signed up with an address that already has an account. The API answers exactly as for a
 * new address (no enumeration); the owner gets a notice instead of a verification link.
 *
 * @param email recipient
 * @param name greeting name
 */
public record ExistingAccountSignupAttemptedEvent(String email, String name) {

  @Override
  public String toString() {
    return "ExistingAccountSignupAttemptedEvent[email=******, name=******]";
  }
}
