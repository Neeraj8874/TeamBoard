package com.teamboard.auth.application.oauth;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * @param userId account
 * @param provider registration id that can no longer sign in as this user
 */
public record OAuthAccountUnlinkedEvent(UUID userId, String provider) implements SecurityEvent {

  @Override
  public String action() {
    return "OAUTH_ACCOUNT_UNLINKED";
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
