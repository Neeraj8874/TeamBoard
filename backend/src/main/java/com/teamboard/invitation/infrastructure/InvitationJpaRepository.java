package com.teamboard.invitation.infrastructure;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code invitations}. Deliberately no {@code findById}. */
interface InvitationJpaRepository extends Repository<InvitationEntity, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<InvitationEntity> findByIdAndOrgId(UUID id, UUID orgId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<InvitationEntity> findByTokenHashAndOrgId(String tokenHash, UUID orgId);

  Page<InvitationEntity> findAllByOrgIdOrderByCreatedAtDescIdDesc(UUID orgId, Pageable pageable);

  @Modifying(flushAutomatically = true)
  @Query(
      "update InvitationEntity i set i.revokedAt = :now"
          + " where i.orgId = :orgId and i.email = :email"
          + " and i.acceptedAt is null and i.revokedAt is null")
  int revokeOutstanding(UUID orgId, String email, Instant now);

  /** The SECURITY DEFINER function from V4; see InvitationRepository#findOrgIdOfPendingToken. */
  @Query(value = "select invitation_org_id(:tokenHash)", nativeQuery = true)
  Optional<UUID> findOrgIdOfPendingToken(String tokenHash);
}
