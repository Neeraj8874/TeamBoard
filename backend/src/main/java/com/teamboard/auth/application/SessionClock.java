package com.teamboard.auth.application;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** Current time plus the session lifetime policy, so expiry is computed in one place. */
@Component
public class SessionClock {

  private final Clock clock;
  private final AuthProperties properties;

  public SessionClock(Clock clock, AuthProperties properties) {
    this.clock = clock;
    this.properties = properties;
  }

  public Instant now() {
    return clock.instant();
  }

  /** Expiry of a refresh token issued now in a session that started at {@code sessionStart}. */
  public Instant refreshTokenExpiry(Instant sessionStart, Instant now) {
    return properties.sessionLifetime().expiryFor(sessionStart, now);
  }
}
