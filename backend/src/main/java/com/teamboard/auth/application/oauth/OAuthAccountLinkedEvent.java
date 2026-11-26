package com.teamboard.auth.application.oauth;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A provider account can now sign in as this user. The owner is notified by email.
 *
 * @param userId account
 * @param provider registration id
 * @param email where to send the notice (the account's address, not the provider's)
 * @param name greeting name
 */
public record OAuthAccountLinkedEvent(UUID userId, String provider, String email, String name)
    implements SecurityEvent {

  @Override
  public String action() {
    return "OAUTH_ACCOUNT_LINKED";
  }

  @Override
  public String toString() {
    return "OAuthAccountLinkedEvent[userId=" + userId + ", provider=" + provider + "]";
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
