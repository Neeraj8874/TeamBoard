package com.teamboard.admin.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A super-admin started impersonating a user. The reason is the super-admin's own justification and
 * is kept in the (platform) audit log.
 *
 * @param impersonationId identifier
 * @param userId the impersonated user
 * @param reason why
 * @param expiresAt hard end
 */
public record ImpersonationStartedEvent(
    UUID impersonationId, UUID userId, String reason, Instant expiresAt) implements SecurityEvent {

  @Override
  public String action() {
    return "IMPERSONATION_STARTED";
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("user", userId));
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of(
        "impersonationId", impersonationId.toString(),
        "reason", reason,
        "expiresAt", expiresAt.toString());
  }

  @Override
  public String toString() {
    return "ImpersonationStartedEvent[impersonationId="
        + impersonationId
        + ", userId="
        + userId
        + ", expiresAt="
        + expiresAt
        + "]";
  }
}
