package com.teamboard.invitation.domain;

import com.teamboard.membership.domain.Role;
import com.teamboard.user.domain.EmailAddress;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * An invitation to join an organization with a role. The emailed token is single use and expires;
 * only its SHA-256 hash is stored. It can be accepted only by a signed-in user whose
 * <em>verified</em> email equals {@link #email}.
 *
 * @param id identifier
 * @param orgId the inviting organization
 * @param email invited address (normalised)
 * @param role role granted on acceptance; never OWNER
 * @param tokenHash SHA-256 hex of the emailed token
 * @param invitedBy the member who sent it
 * @param createdAt when it was sent
 * @param expiresAt end of validity
 * @param acceptedAt when it was accepted
 * @param acceptedBy who accepted it
 * @param revokedAt when it was revoked, or superseded by a newer invitation
 */
public record Invitation(
    UUID id,
    UUID orgId,
    EmailAddress email,
    Role role,
    String tokenHash,
    UUID invitedBy,
    Instant createdAt,
    Instant expiresAt,
    Optional<Instant> acceptedAt,
    Optional<UUID> acceptedBy,
    Optional<Instant> revokedAt) {

  public Invitation {
    if (role == Role.OWNER) {
      throw new IllegalArgumentException("OWNER is never invitable");
    }
  }

  /** The status at {@code now}. */
  public InvitationStatus statusAt(Instant now) {
    if (acceptedAt.isPresent()) {
      return InvitationStatus.ACCEPTED;
    }
    if (revokedAt.isPresent()) {
      return InvitationStatus.REVOKED;
    }
    return now.isBefore(expiresAt) ? InvitationStatus.PENDING : InvitationStatus.EXPIRED;
  }

  public boolean isPendingAt(Instant now) {
    return statusAt(now) == InvitationStatus.PENDING;
  }

  /** This invitation, accepted by {@code userId}. */
  public Invitation acceptedBy(UUID userId, Instant now) {
    return new Invitation(
        id,
        orgId,
        email,
        role,
        tokenHash,
        invitedBy,
        createdAt,
        expiresAt,
        Optional.of(now),
        Optional.of(userId),
        revokedAt);
  }

  /** This invitation, revoked. */
  public Invitation revoked(Instant now) {
    return new Invitation(
        id,
        orgId,
        email,
        role,
        tokenHash,
        invitedBy,
        createdAt,
        expiresAt,
        acceptedAt,
        acceptedBy,
        Optional.of(now));
  }
}
