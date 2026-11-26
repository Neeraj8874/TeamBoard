package com.teamboard.membership.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import com.teamboard.membership.domain.Role;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A member's role changed.
 *
 * @param orgId organization
 * @param actorId who changed it
 * @param memberId whose role changed
 * @param previousRole role before
 * @param newRole role after
 */
public record MemberRoleChangedEvent(
    UUID orgId, UUID actorId, UUID memberId, Role previousRole, Role newRole)
    implements SecurityEvent {

  @Override
  public String action() {
    return "MEMBER_ROLE_CHANGED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("user", memberId));
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of("previousRole", previousRole.name(), "newRole", newRole.name());
  }
}
