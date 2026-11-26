package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.mfa.BackupCodeStore;
import com.teamboard.common.id.IdGenerator;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link BackupCodeStore}. */
@Component
class BackupCodeStoreAdapter implements BackupCodeStore {

  private static final int ONE_ROW = 1;

  private final BackupCodeJpaRepository jpa;
  private final IdGenerator ids;

  BackupCodeStoreAdapter(BackupCodeJpaRepository jpa, IdGenerator ids) {
    this.jpa = jpa;
    this.ids = ids;
  }

  @Override
  public void replaceAll(UUID userId, List<String> codeHashes, Instant now) {
    jpa.deleteAllOf(userId);
    codeHashes.forEach(hash -> jpa.save(new BackupCodeEntity(ids.newId(), userId, hash, now)));
  }

  @Override
  public boolean consume(UUID userId, String codeHash, Instant now) {
    return jpa.markUsed(userId, codeHash, now) == ONE_ROW;
  }

  @Override
  public void deleteAll(UUID userId) {
    jpa.deleteAllOf(userId);
  }

  @Override
  public int countUnused(UUID userId) {
    return jpa.countUnused(userId);
  }
}
