package com.teamboard.comment.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * A comment was deleted (every delete is audited).
 *
 * @param orgId organization
 * @param commentId the deleted comment
 */
public record CommentDeletedEvent(UUID orgId, UUID commentId) implements SecurityEvent {

  @Override
  public String action() {
    return "COMMENT_DELETED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("comment", commentId));
  }
}
