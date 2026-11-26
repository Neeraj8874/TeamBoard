package com.teamboard.auth.application.mfa;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Persistence port for backup codes; only SHA-256 hashes are ever stored. */
public interface BackupCodeStore {

  /** Deletes every code of {@code userId} and stores {@code codeHashes} instead. */
  void replaceAll(UUID userId, List<String> codeHashes, Instant now);

  /**
   * Marks the unused code {@code codeHash} of {@code userId} as used.
   *
   * @return whether such a code existed (concurrent uses of one code: exactly one wins)
   */
  boolean consume(UUID userId, String codeHash, Instant now);

  /** Deletes every code of {@code userId}. */
  void deleteAll(UUID userId);

  /** How many unused codes {@code userId} has left. */
  int countUnused(UUID userId);
}
