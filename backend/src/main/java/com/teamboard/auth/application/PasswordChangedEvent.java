package com.teamboard.auth.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * The password was replaced, by a reset link or by the signed-in user. The owner is notified so an
 * unexpected change is noticed.
 *
 * @param userId account
 * @param email where to send the notice
 * @param name greeting name
 * @param viaReset whether an emailed reset link was used
 */
public record PasswordChangedEvent(UUID userId, String email, String name, boolean viaReset)
    implements SecurityEvent {

  /** After a password reset. */
  public static PasswordChangedEvent reset(UUID userId, String email, String name) {
    return new PasswordChangedEvent(userId, email, name, true);
  }

  /** After a signed-in change. */
  public static PasswordChangedEvent changed(UUID userId, String email, String name) {
    return new PasswordChangedEvent(userId, email, name, false);
  }

  @Override
  public String action() {
    return viaReset ? "PASSWORD_RESET" : "PASSWORD_CHANGED";
  }

  @Override
  public String toString() {
    return "PasswordChangedEvent[userId=" + userId + ", viaReset=" + viaReset + "]";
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
