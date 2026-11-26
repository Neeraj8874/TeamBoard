package com.teamboard.invitation.application;

import com.teamboard.invitation.domain.AlreadyMemberException;
import com.teamboard.invitation.domain.Invitation;
import com.teamboard.membership.application.MembershipRepository;
import com.teamboard.membership.application.OrgNotFoundException;
import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.MembershipChangeForbiddenException;
import com.teamboard.membership.domain.Role;
import com.teamboard.membership.domain.RoleAssignmentPolicy;
import com.teamboard.org.application.OrganizationService;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.user.application.UserNotFoundException;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sending invitations. The permission check ({@code member:invite}) has run; this applies the
 * role-assignment rule against the inviter's role as it is now in the database, refuses existing
 * members, and rate-limits per inviter because each invitation emails an arbitrary address.
 */
@Service
public class InvitationService {

  private final InvitationIssuer issuer;
  private final MembershipRepository memberships;
  private final UserRepository users;
  private final OrganizationService organizations;
  private final RateLimiter rateLimiter;

  public InvitationService(
      InvitationIssuer issuer,
      MembershipRepository memberships,
      UserRepository users,
      OrganizationService organizations,
      RateLimiter rateLimiter) {
    this.issuer = issuer;
    this.memberships = memberships;
    this.users = users;
    this.organizations = organizations;
    this.rateLimiter = rateLimiter;
  }

  /**
   * Invites {@code email} to the actor's org as {@code role}.
   *
   * @throws MembershipChangeForbiddenException if the inviter's role cannot grant {@code role}
   * @throws AlreadyMemberException if that address already belongs to a member
   */
  @Transactional
  public InvitationView invite(Actor actor, EmailAddress email, Role role) {
    rateLimiter.enforce(RateLimitPolicy.INVITATION_PER_USER, actor.userId().toString());
    Role inviterRole =
        memberships.findRole(actor.orgId(), actor.userId()).orElseThrow(OrgNotFoundException::new);
    RoleAssignmentPolicy.checkAssign(inviterRole, role).ifPresent(InvitationService::fail);
    boolean alreadyMember =
        users
            .findByEmail(email)
            .flatMap(user -> memberships.findRole(actor.orgId(), user.id()))
            .isPresent();
    if (alreadyMember) {
      throw new AlreadyMemberException();
    }
    String inviterName =
        users.findById(actor.userId()).orElseThrow(UserNotFoundException::new).name();
    String organizationName = organizations.get(actor.orgId()).name();
    Invitation invitation = issuer.issue(actor, email, role, organizationName, inviterName);
    return InvitationView.of(invitation, invitation.createdAt());
  }

  private static void fail(MembershipChangeForbiddenException refusal) {
    throw refusal;
  }
}
