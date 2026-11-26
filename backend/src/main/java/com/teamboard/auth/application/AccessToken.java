package com.teamboard.auth.application;

import java.time.Instant;

/**
 * A signed access token (JWT).
 *
 * @param value the compact JWS
 * @param expiresAt its {@code exp} claim
 */
public record AccessToken(String value, Instant expiresAt) {

  @Override
  public String toString() {
    return "AccessToken[value=******, expiresAt=" + expiresAt + "]";
  }
}
