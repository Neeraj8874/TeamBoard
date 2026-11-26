package com.teamboard.auth.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Published when repeated failures lock an account; the owner is notified by email.
 *
 * @param userId locked account
 * @param email where to send the notice
 * @param name greeting name
 * @param lockedUntil end of the lock
 */
public record AccountLockedEvent(UUID userId, String email, String name, Instant lockedUntil)
    implements SecurityEvent {

  @Override
  public String action() {
    return "ACCOUNT_LOCKED";
  }

  @Override
  public String toString() {
    return "AccountLockedEvent[userId=" + userId + ", lockedUntil=" + lockedUntil + "]";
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
    return Map.of("lockedUntil", lockedUntil.toString());
  }

  @Override
  public boolean auditedOnRollback() {
    return true;
  }
}
