package com.teamboard.membership.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import com.teamboard.membership.domain.Role;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A member was removed from an organization.
 *
 * @param orgId organization
 * @param actorId who removed them
 * @param memberId who was removed
 * @param role the role they held
 */
public record MemberRemovedEvent(UUID orgId, UUID actorId, UUID memberId, Role role)
    implements SecurityEvent {

  @Override
  public String action() {
    return "MEMBER_REMOVED";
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
    return Map.of("role", role.name());
  }
}
