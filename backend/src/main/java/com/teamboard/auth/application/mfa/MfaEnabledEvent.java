package com.teamboard.auth.application.mfa;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * @param userId whose sign-in now requires a second factor
 */
public record MfaEnabledEvent(UUID userId) implements SecurityEvent {

  @Override
  public String action() {
    return "MFA_ENABLED";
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
