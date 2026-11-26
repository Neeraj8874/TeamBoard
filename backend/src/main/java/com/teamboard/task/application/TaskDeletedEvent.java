package com.teamboard.task.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * A task was deleted (every delete is audited).
 *
 * @param orgId organization
 * @param taskId the deleted task
 */
public record TaskDeletedEvent(UUID orgId, UUID taskId) implements SecurityEvent {

  @Override
  public String action() {
    return "TASK_DELETED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("task", taskId));
  }
}
