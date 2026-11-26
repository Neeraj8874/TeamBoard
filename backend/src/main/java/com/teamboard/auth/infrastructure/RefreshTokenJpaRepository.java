package com.teamboard.auth.infrastructure;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code refresh_tokens}; only {@link RefreshTokenStoreAdapter} uses it. */
interface RefreshTokenJpaRepository extends Repository<RefreshTokenEntity, UUID> {

  RefreshTokenEntity save(RefreshTokenEntity entity);

  Optional<RefreshTokenEntity> findById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from RefreshTokenEntity t where t.tokenHash = :tokenHash")
  Optional<RefreshTokenEntity> findByTokenHashForUpdate(String tokenHash);

  @Query(
      "select t from RefreshTokenEntity t where t.userId = :userId and t.revokedAt is null"
          + " and t.expiresAt > :now")
  Page<RefreshTokenEntity> findActiveByUser(UUID userId, Instant now, Pageable pageable);

  @Query(
      "select count(t) > 0 from RefreshTokenEntity t where t.userId = :userId"
          + " and t.familyId = :familyId and t.revokedAt is null and t.expiresAt > :now")
  boolean existsActive(UUID userId, UUID familyId, Instant now);

  @Query(
      "select distinct t.familyId from RefreshTokenEntity t where t.userId = :userId"
          + " and t.revokedAt is null and t.expiresAt > :now")
  List<UUID> findActiveFamilyIds(UUID userId, Instant now);

  @Modifying(flushAutomatically = true)
  @Query(
      "update RefreshTokenEntity t set t.revokedAt = :now"
          + " where t.familyId = :familyId and t.revokedAt is null")
  int revokeFamily(UUID familyId, Instant now);

  @Modifying(flushAutomatically = true)
  @Query(
      "update RefreshTokenEntity t set t.revokedAt = :now"
          + " where t.userId = :userId and t.revokedAt is null")
  int revokeAllOfUser(UUID userId, Instant now);

  @Modifying(flushAutomatically = true)
  @Query(
      "update RefreshTokenEntity t set t.revokedAt = :now"
          + " where t.userId = :userId and t.familyId <> :keptFamilyId and t.revokedAt is null")
  int revokeAllOfUserExcept(UUID userId, UUID keptFamilyId, Instant now);

  @Modifying(flushAutomatically = true)
  @Query("delete from RefreshTokenEntity t where t.expiresAt < :cutoff")
  int deleteExpiredBefore(Instant cutoff);
}
