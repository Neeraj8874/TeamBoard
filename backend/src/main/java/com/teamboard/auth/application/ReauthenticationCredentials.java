package com.teamboard.auth.application;

import java.util.Optional;

/**
 * What a user presents to enter sudo mode: their password if the account has one, and a TOTP or
 * backup code if it has MFA. Both are required when both exist.
 *
 * @param password the account password
 * @param code a TOTP or backup code
 */
public record ReauthenticationCredentials(Optional<String> password, Optional<String> code) {

  @Override
  public String toString() {
    return "ReauthenticationCredentials[******]";
  }
}
