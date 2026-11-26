package com.teamboard.auth.application.mfa;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * @param userId whose previous backup codes stopped working
 */
public record BackupCodesRegeneratedEvent(UUID userId) implements SecurityEvent {

  @Override
  public String action() {
    return "MFA_BACKUP_CODES_REGENERATED";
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
