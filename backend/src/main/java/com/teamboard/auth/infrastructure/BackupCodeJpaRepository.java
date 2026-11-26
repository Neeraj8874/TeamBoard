package com.teamboard.auth.infrastructure;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code mfa_backup_codes}; only {@link BackupCodeStoreAdapter} uses it. */
interface BackupCodeJpaRepository extends Repository<BackupCodeEntity, UUID> {

  BackupCodeEntity save(BackupCodeEntity entity);

  /** A conditional update: of two concurrent uses of one code, exactly one changes a row. */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update BackupCodeEntity c set c.usedAt = :now"
          + " where c.userId = :userId and c.codeHash = :codeHash and c.usedAt is null")
  int markUsed(UUID userId, String codeHash, Instant now);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from BackupCodeEntity c where c.userId = :userId")
  int deleteAllOf(UUID userId);

  @Query("select count(c) from BackupCodeEntity c where c.userId = :userId and c.usedAt is null")
  int countUnused(UUID userId);
}
