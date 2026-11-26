package com.teamboard.auth.application;

import com.teamboard.auth.domain.RefreshToken;
import com.teamboard.common.web.ClientContext;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ends sessions completely: revokes the refresh-token family in the database <em>and</em> puts the
 * session id on the Redis deny-list, so access tokens already issued stop working at once instead
 * of living out their 15 minutes. Every revocation path goes through here.
 */
@Component
public class SessionRevoker {

  private final RefreshTokenStore store;
  private final RevokedSessions revokedSessions;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  public SessionRevoker(
      RefreshTokenStore store,
      RevokedSessions revokedSessions,
      ApplicationEventPublisher events,
      Clock clock) {
    this.store = store;
    this.revokedSessions = revokedSessions;
    this.events = events;
    this.clock = clock;
  }

  /** Ends one session of {@code userId}. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void revokeSession(UUID userId, UUID sessionId, SessionRevocationReason reason) {
    store.revokeFamily(sessionId, clock.instant());
    revokedSessions.revoke(List.of(sessionId));
    events.publishEvent(new SessionsRevokedEvent(userId, List.of(sessionId), reason));
  }

  /** Ends every session of {@code userId}. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void revokeAllSessions(UUID userId, SessionRevocationReason reason) {
    List<UUID> sessionIds = store.revokeAllOfUser(userId, clock.instant());
    revokedSessions.revoke(sessionIds);
    events.publishEvent(new SessionsRevokedEvent(userId, sessionIds, reason));
  }

  /**
   * Ends every session of {@code userId} except {@code currentSessionId}: after a credential change
   * the user stays signed in where they made it, and everywhere else must sign in again.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void revokeOtherSessions(
      UUID userId, UUID currentSessionId, SessionRevocationReason reason) {
    List<UUID> sessionIds = store.revokeAllOfUserExcept(userId, currentSessionId, clock.instant());
    revokedSessions.revoke(sessionIds);
    events.publishEvent(new SessionsRevokedEvent(userId, sessionIds, reason));
  }

  /** Reacts to a reused refresh token: the whole family is considered stolen. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void revokeCompromisedSession(RefreshToken reused, ClientContext client) {
    revokeSession(reused.userId(), reused.familyId(), SessionRevocationReason.TOKEN_REUSE);
    events.publishEvent(
        new RefreshTokenReuseDetectedEvent(
            reused.userId(), reused.familyId(), client.ipAddress(), client.userAgent()));
  }
}
