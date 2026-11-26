package com.teamboard.auth.application.mfa;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * The second factor was removed. The owner is notified, so an attacker who did this is noticed.
 *
 * @param userId account
 * @param email where to send the notice
 * @param name greeting name
 */
public record MfaDisabledEvent(UUID userId, String email, String name) implements SecurityEvent {

  @Override
  public String action() {
    return "MFA_DISABLED";
  }

  @Override
  public String toString() {
    return "MfaDisabledEvent[userId=" + userId + "]";
  }

  @Override
  public Optional<UUID> auditSubjectUserId() {
    return Optional.of(userId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("user", userId));
  }
}
