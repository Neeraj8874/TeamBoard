package com.teamboard.auth.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * A refresh token that had already been rotated was presented again: either the legitimate client
 * or an attacker holds a stolen copy. The whole session has been revoked.
 *
 * @param userId session owner
 * @param sessionId the revoked session (token family)
 * @param ipAddress address that presented the old token
 * @param userAgent user agent that presented the old token
 */
public record RefreshTokenReuseDetectedEvent(
    UUID userId, UUID sessionId, String ipAddress, String userAgent) implements SecurityEvent {

  @Override
  public String action() {
    return "SECURITY_TOKEN_REUSE";
  }

  @Override
  public Optional<UUID> auditSubjectUserId() {
    return Optional.of(userId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("session", sessionId));
  }

  @Override
  public boolean auditedOnRollback() {
    return true;
  }
}
