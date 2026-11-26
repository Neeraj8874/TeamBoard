package com.teamboard.invitation.application;

import com.teamboard.invitation.domain.Invitation;
import com.teamboard.invitation.domain.InvitationNotFoundException;
import com.teamboard.invitation.domain.InvitationNotPendingException;
import com.teamboard.invitation.domain.InvitationStatus;
import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.MembershipChangeForbiddenException;
import com.teamboard.membership.domain.RoleAssignmentPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Listing and revoking an org's invitations ({@code member:invite}). */
@Service
public class InvitationManagementService {

  private final InvitationRepository invitations;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public InvitationManagementService(
      InvitationRepository invitations, Clock clock, ApplicationEventPublisher events) {
    this.invitations = invitations;
    this.clock = clock;
    this.events = events;
  }

  /** The org's invitations, newest first, with their status now. */
  @Transactional(readOnly = true)
  public Page<InvitationView> list(UUID orgId, Pageable pageable) {
    Instant now = clock.instant();
    return invitations.findAllByOrgId(orgId, pageable).map(i -> InvitationView.of(i, now));
  }

  /**
   * Revokes an invitation so its link stops working. Revoking a revoked or expired invitation is a
   * no-op. An invitation for a role the actor could not grant is not theirs to revoke either.
   *
   * @throws InvitationNotFoundException if it is not an invitation of the actor's org
   * @throws InvitationNotPendingException if it was already accepted
   * @throws MembershipChangeForbiddenException if the actor's role cannot grant its role
   */
  @Transactional
  public void revoke(Actor actor, UUID invitationId) {
    Invitation invitation =
        invitations
            .findByIdAndOrgIdForUpdate(invitationId, actor.orgId())
            .orElseThrow(InvitationNotFoundException::new);
    RoleAssignmentPolicy.checkAssign(actor.role(), invitation.role())
        .ifPresent(InvitationManagementService::fail);
    Instant now = clock.instant();
    InvitationStatus status = invitation.statusAt(now);
    if (status == InvitationStatus.ACCEPTED) {
      throw new InvitationNotPendingException();
    }
    if (status == InvitationStatus.PENDING) {
      invitations.update(invitation.revoked(now));
      events.publishEvent(new InvitationRevokedEvent(actor.orgId(), invitationId, actor.userId()));
    }
  }

  private static void fail(MembershipChangeForbiddenException refusal) {
    throw refusal;
  }
}
