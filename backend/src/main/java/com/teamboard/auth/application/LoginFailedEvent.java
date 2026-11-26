package com.teamboard.auth.application;

import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * @param userId the targeted account, when the email belongs to one
 * @param ipAddress client address
 */
public record LoginFailedEvent(Optional<UUID> userId, String ipAddress) implements SecurityEvent {

  @Override
  public String action() {
    return "LOGIN_FAILURE";
  }

  @Override
  public Optional<UUID> auditSubjectUserId() {
    return userId;
  }

  @Override
  public boolean auditedOnRollback() {
    return true;
  }
}
