package com.teamboard.membership.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Ownership of an organization changed hands; the previous owner is now an ADMIN.
 *
 * @param orgId organization
 * @param previousOwnerId who transferred it
 * @param newOwnerId who owns it now
 */
public record OwnershipTransferredEvent(UUID orgId, UUID previousOwnerId, UUID newOwnerId)
    implements SecurityEvent {

  @Override
  public String action() {
    return "OWNERSHIP_TRANSFERRED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("user", newOwnerId));
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of("previousOwnerId", previousOwnerId.toString());
  }
}
