package com.teamboard.auth.application;

import java.util.Collection;
import java.util.UUID;

/**
 * Deny-list of ended sessions, consulted by the access-token validator on every request. Without it
 * a logged-out or stolen session's access token would stay valid until it expires.
 *
 * <p>Entries only need to outlive the access-token lifetime: after that, every token of the session
 * has expired anyway.
 */
public interface RevokedSessions {

  /** Marks the given sessions as ended. */
  void revoke(Collection<UUID> sessionIds);

  /** Whether the session has been ended. */
  boolean isRevoked(UUID sessionId);
}
