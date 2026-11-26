package com.teamboard.invitation.application;

import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.invitation.domain.Invitation;
import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.Role;
import com.teamboard.user.domain.EmailAddress;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the invitation row and requests the email. Any outstanding invitation of the same address
 * is revoked first, so only the newest link works.
 */
@Component
public class InvitationIssuer {

  private final InvitationRepository invitations;
  private final SecureTokenGenerator tokens;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;
  private final InvitationProperties properties;

  public InvitationIssuer(
      InvitationRepository invitations,
      SecureTokenGenerator tokens,
      IdGenerator ids,
      Clock clock,
      ApplicationEventPublisher events,
      InvitationProperties properties) {
    this.invitations = invitations;
    this.tokens = tokens;
    this.ids = ids;
    this.clock = clock;
    this.events = events;
    this.properties = properties;
  }

  /**
   * Issues an invitation from {@code inviter} to {@code email}. The raw token leaves this method
   * only inside the mail event, which is delivered after commit.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Invitation issue(
      Actor inviter, EmailAddress email, Role role, String organizationName, String inviterName) {
    Instant now = clock.instant();
    invitations.revokeOutstanding(inviter.orgId(), email, now);
    String rawToken = tokens.newToken();
    Invitation invitation =
        new Invitation(
            ids.newId(),
            inviter.orgId(),
            email,
            role,
            TokenHashing.sha256Hex(rawToken),
            inviter.userId(),
            now,
            now.plus(properties.ttl()),
            Optional.empty(),
            Optional.empty(),
            Optional.empty());
    invitations.add(invitation);
    events.publishEvent(
        new InvitationMailRequestedEvent(
            email.value(), organizationName, inviterName, role, rawToken, properties.ttl()));
    events.publishEvent(
        new InvitationCreatedEvent(inviter.orgId(), invitation.id(), inviter.userId(), role));
    return invitation;
  }
}
