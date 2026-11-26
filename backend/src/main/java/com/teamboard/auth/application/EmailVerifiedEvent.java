package com.teamboard.auth.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * @param userId the user whose address is now verified
 */
public record EmailVerifiedEvent(UUID userId) implements SecurityEvent {

  @Override
  public String action() {
    return "EMAIL_VERIFIED";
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
