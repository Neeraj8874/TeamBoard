package com.teamboard.invitation.application;

import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.tenant.TenantContext;
import com.teamboard.invitation.domain.InvalidInvitationException;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Accepting an invitation. The invitee is not a member yet, so no permission check can bind the
 * tenant for them. Instead the token itself identifies the org: the only cross-tenant lookup
 * ({@link InvitationRepository#findOrgIdOfPendingToken}) maps the token to its org, and the
 * acceptance then runs as an ordinary transaction <em>inside</em> that tenant, under the Hibernate
 * filter and RLS like any other tenant write.
 *
 * <p>Deliberately not transactional: the tenant must be bound before the transaction begins.
 */
@Service
public class InvitationAcceptanceService {

  private final InvitationRepository invitations;
  private final InvitationAcceptor acceptor;

  public InvitationAcceptanceService(
      InvitationRepository invitations, InvitationAcceptor acceptor) {
    this.invitations = invitations;
    this.acceptor = acceptor;
  }

  /**
   * Makes {@code userId} a member with the invited role.
   *
   * @throws InvalidInvitationException for an unknown, expired, revoked or used token alike
   */
  public AcceptedInvitation accept(UUID userId, String rawToken) {
    String tokenHash = TokenHashing.sha256Hex(rawToken);
    UUID orgId =
        invitations.findOrgIdOfPendingToken(tokenHash).orElseThrow(InvalidInvitationException::new);
    return TenantContext.callAs(orgId, () -> acceptor.accept(orgId, tokenHash, userId));
  }
}
