package com.teamboard.auth.application;

import com.teamboard.auth.domain.RefreshToken;
import com.teamboard.auth.domain.SessionNotFoundException;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The sessions page and logout: list, revoke one, revoke the current one, revoke all. */
@Service
public class SessionManagementService {

  private final RefreshTokenStore store;
  private final SessionRevoker revoker;
  private final SessionClock sessionClock;

  public SessionManagementService(
      RefreshTokenStore store, SessionRevoker revoker, SessionClock sessionClock) {
    this.store = store;
    this.revoker = revoker;
    this.sessionClock = sessionClock;
  }

  /** The caller's active sessions, most recently used first. */
  @Transactional(readOnly = true)
  public Page<SessionView> listSessions(UUID userId, UUID currentSessionId, Pageable pageable) {
    return store
        .findActiveByUser(userId, sessionClock.now(), pageable)
        .map(token -> toView(token, currentSessionId));
  }

  /**
   * Ends one of the caller's sessions. Someone else's session id answers 404, exactly like an
   * unknown one, so session ids cannot be probed.
   */
  @Transactional
  public void revokeSession(UUID userId, UUID sessionId) {
    if (!store.isActiveSessionOf(userId, sessionId, sessionClock.now())) {
      throw new SessionNotFoundException();
    }
    revoker.revokeSession(userId, sessionId, SessionRevocationReason.REVOKED_BY_USER);
  }

  /** Logout: ends the session making the request. Idempotent. */
  @Transactional
  public void logout(UUID userId, UUID currentSessionId) {
    revoker.revokeSession(userId, currentSessionId, SessionRevocationReason.LOGOUT);
  }

  /** Logout on all devices. */
  @Transactional
  public void logoutEverywhere(UUID userId) {
    revoker.revokeAllSessions(userId, SessionRevocationReason.LOGOUT_ALL);
  }

  private static SessionView toView(RefreshToken token, UUID currentSessionId) {
    return new SessionView(
        token.familyId(),
        token.origin().ipAddress(),
        token.origin().userAgent(),
        token.sessionStartedAt(),
        token.createdAt(),
        token.familyId().equals(currentSessionId));
  }
}
