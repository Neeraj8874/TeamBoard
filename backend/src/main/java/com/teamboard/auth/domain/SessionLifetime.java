package com.teamboard.auth.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * How long refresh tokens live.
 *
 * @param tokenTtl lifetime of each refresh token; using it before expiry yields a fresh one
 *     (sliding window)
 * @param maxSessionLifetime absolute cap from login, after which the user must sign in again no
 *     matter how active the session is; bounds the value of a silently stolen token family
 */
public record SessionLifetime(Duration tokenTtl, Duration maxSessionLifetime) {

  /** Expiry of a token issued at {@code now} in a session that began at {@code sessionStart}. */
  public Instant expiryFor(Instant sessionStart, Instant now) {
    Instant sliding = now.plus(tokenTtl);
    Instant absolute = sessionStart.plus(maxSessionLifetime);
    return sliding.isBefore(absolute) ? sliding : absolute;
  }
}
