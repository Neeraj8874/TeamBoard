package com.teamboard.auth.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * A session confirmed its password for sudo mode.
 *
 * @param userId who
 * @param sessionId which session is now in sudo mode
 */
public record ReauthenticatedEvent(UUID userId, UUID sessionId) implements SecurityEvent {

  @Override
  public String action() {
    return "REAUTHENTICATED";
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
