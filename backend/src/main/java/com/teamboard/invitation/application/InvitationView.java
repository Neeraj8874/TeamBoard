package com.teamboard.invitation.application;

import com.teamboard.invitation.domain.Invitation;
import com.teamboard.invitation.domain.InvitationStatus;
import com.teamboard.membership.domain.Role;
import java.time.Instant;
import java.util.UUID;

/**
 * An invitation as admins see it. Never carries the token or its hash.
 *
 * @param id identifier
 * @param email invited address
 * @param role role granted on acceptance
 * @param status status now
 * @param invitedBy who sent it
 * @param createdAt when it was sent
 * @param expiresAt end of validity
 */
public record InvitationView(
    UUID id,
    String email,
    Role role,
    InvitationStatus status,
    UUID invitedBy,
    Instant createdAt,
    Instant expiresAt) {

  public static InvitationView of(Invitation invitation, Instant now) {
    return new InvitationView(
        invitation.id(),
        invitation.email().value(),
        invitation.role(),
        invitation.statusAt(now),
        invitation.invitedBy(),
        invitation.createdAt(),
        invitation.expiresAt());
  }
}
