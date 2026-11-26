package com.teamboard.auth.application.oauth;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * An account was created from a provider sign-in (no password yet).
 *
 * @param userId the new account
 * @param provider registration id
 */
public record OAuthUserRegisteredEvent(UUID userId, String provider) implements SecurityEvent {

  @Override
  public String action() {
    return "OAUTH_SIGNUP";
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
    return Map.of("provider", provider);
  }
}
