package com.teamboard.auth.application;

import java.time.Instant;

/**
 * A refresh token value as handed to the client, exactly once. The server keeps only its hash.
 *
 * @param value the opaque token
 * @param expiresAt end of validity (the cookie's expiry)
 */
public record IssuedRefreshToken(String value, Instant expiresAt) {

  @Override
  public String toString() {
    return "IssuedRefreshToken[value=******, expiresAt=" + expiresAt + "]";
  }
}
