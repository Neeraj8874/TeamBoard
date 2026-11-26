package com.teamboard.auth.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * @param userId session owner
 * @param sessionIds the ended sessions
 * @param reason why they were ended
 */
public record SessionsRevokedEvent(
    UUID userId, List<UUID> sessionIds, SessionRevocationReason reason) implements SecurityEvent {

  public SessionsRevokedEvent {
    sessionIds = List.copyOf(sessionIds);
  }

  @Override
  public String action() {
    return reason == SessionRevocationReason.LOGOUT ? "LOGOUT" : "SESSIONS_REVOKED";
  }

  @Override
  public Optional<UUID> auditSubjectUserId() {
    return Optional.of(userId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("user", userId));
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of("reason", reason.name(), "sessions", Integer.toString(sessionIds.size()));
  }
}
