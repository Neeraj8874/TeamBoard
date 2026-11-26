package com.teamboard.invitation.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Optional;
import java.util.UUID;

/**
 * An invitation was revoked.
 *
 * @param orgId organization
 * @param invitationId the invitation
 * @param actorId who revoked it
 */
public record InvitationRevokedEvent(UUID orgId, UUID invitationId, UUID actorId)
    implements SecurityEvent {

  @Override
  public String action() {
    return "INVITATION_REVOKED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("invitation", invitationId));
  }
}
