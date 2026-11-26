package com.teamboard.invitation.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import com.teamboard.membership.domain.Role;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * An invitation was sent.
 *
 * @param orgId organization
 * @param invitationId the invitation
 * @param actorId who sent it
 * @param role the role offered
 */
public record InvitationCreatedEvent(UUID orgId, UUID invitationId, UUID actorId, Role role)
    implements SecurityEvent {

  @Override
  public String action() {
    return "INVITATION_CREATED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("invitation", invitationId));
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of("role", role.name());
  }
}
