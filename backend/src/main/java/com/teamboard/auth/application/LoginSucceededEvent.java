package com.teamboard.auth.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * @param userId who signed in
 * @param sessionId the new session
 * @param ipAddress client address
 */
public record LoginSucceededEvent(UUID userId, UUID sessionId, String ipAddress)
    implements SecurityEvent {

  @Override
  public String action() {
    return "LOGIN_SUCCESS";
  }

  @Override
  public Optional<UUID> auditSubjectUserId() {
    return Optional.of(userId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("session", sessionId));
  }
}
