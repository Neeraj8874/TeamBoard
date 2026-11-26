package com.teamboard.project.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * A project was deleted (every delete is audited).
 *
 * @param orgId organization
 * @param projectId the deleted project
 */
public record ProjectDeletedEvent(UUID orgId, UUID projectId) implements SecurityEvent {

  @Override
  public String action() {
    return "PROJECT_DELETED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("project", projectId));
  }
}
