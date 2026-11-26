package com.teamboard.invitation.application;

import com.teamboard.invitation.domain.Invitation;
import com.teamboard.user.domain.EmailAddress;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Persistence port for invitations. Every lookup but one names the org. */
public interface InvitationRepository {

  void add(Invitation invitation);

  /** Writes the outcome (accepted or revoked) of an existing invitation. */
  void update(Invitation invitation);

  /** The invitation, row-locked until the transaction ends. */
  Optional<Invitation> findByIdAndOrgIdForUpdate(UUID invitationId, UUID orgId);

  /**
   * The invitation with this token hash in {@code orgId}, row-locked until the transaction ends.
   */
  Optional<Invitation> findByTokenHashAndOrgIdForUpdate(String tokenHash, UUID orgId);

  /** The org's invitations, newest first. */
  Page<Invitation> findAllByOrgId(UUID orgId, Pageable pageable);

  /** Revokes any outstanding invitation of {@code email} to {@code orgId}. */
  void revokeOutstanding(UUID orgId, EmailAddress email, Instant now);

  /**
   * The org that issued the pending invitation with this token hash. The only lookup across
   * tenants: the invitee is not a member yet, so RLS hides the row from them. It reveals nothing
   * but the org id, and only to the holder of the 256-bit token.
   */
  Optional<UUID> findOrgIdOfPendingToken(String tokenHash);
}
