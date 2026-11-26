package com.teamboard.invitation.application;

import com.teamboard.invitation.domain.AlreadyMemberException;
import com.teamboard.invitation.domain.InvalidInvitationException;
import com.teamboard.invitation.domain.Invitation;
import com.teamboard.invitation.domain.InvitationEmailMismatchException;
import com.teamboard.invitation.domain.InvitationEmailNotVerifiedException;
import com.teamboard.membership.application.MembershipRegistry;
import com.teamboard.membership.application.MembershipRepository;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The in-tenant half of {@link InvitationAcceptanceService}. Must be called with the invitation's
 * org bound in {@code TenantContext}; it starts its own transaction, so the tenant applies to every
 * statement.
 */
@Component
public class InvitationAcceptor {

  private final InvitationRepository invitations;
  private final UserRepository users;
  private final MembershipRepository memberships;
  private final MembershipRegistry registry;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public InvitationAcceptor(
      InvitationRepository invitations,
      UserRepository users,
      MembershipRepository memberships,
      MembershipRegistry registry,
      Clock clock,
      ApplicationEventPublisher events) {
    this.invitations = invitations;
    this.users = users;
    this.memberships = memberships;
    this.registry = registry;
    this.clock = clock;
    this.events = events;
  }

  /**
   * Checks, in this order: the invitation is pending (locked, so two accepts cannot both succeed);
   * the user's email is verified; it is the invited address; they are not a member already. Only
   * then is the membership created and the invitation consumed.
   */
  @Transactional
  public AcceptedInvitation accept(UUID orgId, String tokenHash, UUID userId) {
    Instant now = clock.instant();
    Invitation invitation =
        invitations
            .findByTokenHashAndOrgIdForUpdate(tokenHash, orgId)
            .filter(candidate -> candidate.isPendingAt(now))
            .orElseThrow(InvalidInvitationException::new);
    User user = users.findById(userId).orElseThrow(InvalidInvitationException::new);
    if (!user.isEmailVerified()) {
      throw new InvitationEmailNotVerifiedException();
    }
    if (!user.email().equals(invitation.email())) {
      throw new InvitationEmailMismatchException();
    }
    if (memberships.findRole(orgId, userId).isPresent()) {
      throw new AlreadyMemberException();
    }
    registry.addMember(orgId, userId, invitation.role());
    invitations.update(invitation.acceptedBy(userId, now));
    events.publishEvent(
        new InvitationAcceptedEvent(orgId, invitation.id(), userId, invitation.role()));
    return new AcceptedInvitation(orgId, invitation.role());
  }
}
