package com.teamboard.auth.application;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Store of when each session last proved its credentials (login or re-authentication). */
public interface RecentAuthentications {

  /**
   * Records that {@code sessionId} authenticated at {@code at}; forgotten after {@code retention}.
   */
  void record(UUID sessionId, Instant at, Duration retention);

  /** When {@code sessionId} last authenticated, if that is still remembered. */
  Optional<Instant> lastAuthenticatedAt(UUID sessionId);
}
