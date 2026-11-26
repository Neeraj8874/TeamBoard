package com.teamboard.admin.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * An impersonation was ended before its expiry. Published from the impersonation token itself, so
 * the audit entry carries both the user and the impersonator.
 *
 * @param impersonationId identifier
 * @param userId the impersonated user
 */
public record ImpersonationEndedEvent(UUID impersonationId, UUID userId) implements SecurityEvent {

  @Override
  public String action() {
    return "IMPERSONATION_ENDED";
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("user", userId));
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of("impersonationId", impersonationId.toString());
  }
}
