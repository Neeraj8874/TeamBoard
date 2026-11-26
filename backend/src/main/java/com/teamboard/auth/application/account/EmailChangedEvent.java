package com.teamboard.auth.application.account;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * The account moved to a new address. The <em>old</em> address is notified (the spec), so the real
 * owner learns of a change they did not make.
 *
 * @param userId account
 * @param previousEmail where to send the notice
 * @param newEmail the new address, masked in the notice
 * @param name greeting name
 */
public record EmailChangedEvent(UUID userId, String previousEmail, String newEmail, String name)
    implements SecurityEvent {

  @Override
  public String action() {
    return "EMAIL_CHANGED";
  }

  @Override
  public String toString() {
    return "EmailChangedEvent[userId=" + userId + "]";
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
