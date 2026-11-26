package com.teamboard.auth.application;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Sudo mode: whether the current session proved its credentials within the configured window. A
 * login counts; so does {@code POST /api/sessions/current/reauthenticate}. A token refresh does
 * not: it proves possession of a cookie, not knowledge of the password.
 *
 * <p>Tracked per session ({@code sid}), so re-authenticating on one device unlocks nothing on
 * another. Fails closed: if the store is unreachable, nothing counts as recent.
 */
@Component
public class RecentAuthentication {

  private static final Logger LOG = LoggerFactory.getLogger(RecentAuthentication.class);

  private final RecentAuthentications store;
  private final RecentAuthenticationProperties properties;
  private final Clock clock;

  public RecentAuthentication(
      RecentAuthentications store, RecentAuthenticationProperties properties, Clock clock) {
    this.store = store;
    this.properties = properties;
    this.clock = clock;
  }

  /** Marks {@code sessionId} as freshly authenticated. */
  public void record(UUID sessionId) {
    store.record(sessionId, clock.instant(), properties.window());
  }

  /** Whether {@code sessionId} authenticated within the window. */
  public boolean isRecent(UUID sessionId) {
    Instant oldestAccepted = clock.instant().minus(properties.window());
    try {
      return store
          .lastAuthenticatedAt(sessionId)
          .filter(at -> !at.isBefore(oldestAccepted))
          .isPresent();
    } catch (DataAccessException storeUnavailable) {
      LOG.warn("Recent-authentication store unavailable; requiring re-authentication");
      return false;
    }
  }

  /** A password login is a fresh authentication of the new session. */
  @EventListener
  public void onLogin(LoginSucceededEvent event) {
    record(event.sessionId());
  }
}
