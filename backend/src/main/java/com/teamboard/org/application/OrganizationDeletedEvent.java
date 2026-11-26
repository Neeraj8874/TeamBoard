package com.teamboard.org.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * An organization and everything in it was deleted.
 *
 * @param orgId the deleted tenant
 * @param deletedBy its owner
 */
public record OrganizationDeletedEvent(UUID orgId, UUID deletedBy) implements SecurityEvent {

  @Override
  public String action() {
    return "ORG_DELETED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("organization", orgId));
  }
}
