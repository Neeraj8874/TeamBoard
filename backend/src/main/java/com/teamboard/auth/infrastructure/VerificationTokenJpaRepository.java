package com.teamboard.auth.infrastructure;

import com.teamboard.auth.domain.VerificationTokenType;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code verification_tokens}. */
interface VerificationTokenJpaRepository extends Repository<VerificationTokenEntity, UUID> {

  Optional<VerificationTokenEntity> findById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from VerificationTokenEntity t where t.tokenHash = :tokenHash")
  Optional<VerificationTokenEntity> findByTokenHashForUpdate(String tokenHash);

  @Modifying(flushAutomatically = true)
  @Query(
      "update VerificationTokenEntity t set t.usedAt = :now"
          + " where t.userId = :userId and t.type = :type and t.usedAt is null")
  int invalidateOutstanding(UUID userId, VerificationTokenType type, Instant now);

  @Modifying(flushAutomatically = true)
  @Query("delete from VerificationTokenEntity t where t.expiresAt < :cutoff")
  int deleteExpiredBefore(Instant cutoff);
}
