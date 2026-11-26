package com.teamboard.auth.application.mfa;

import com.teamboard.auth.domain.mfa.BackupCode;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Generates a fresh set of backup codes, replacing any previous set. */
@Component
public class BackupCodeIssuer {

  private final BackupCodeStore store;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public BackupCodeIssuer(BackupCodeStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  /**
   * @return the new codes in clear, to be shown to the user exactly once
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public List<String> issue(UUID userId) {
    List<String> codes = BackupCode.generate(random);
    store.replaceAll(
        userId,
        codes.stream().map(code -> BackupCode.hashOf(code).orElseThrow()).toList(),
        clock.instant());
    return codes;
  }

  /** How many unused codes the user has. */
  public int remaining(UUID userId) {
    return store.countUnused(userId);
  }

  /** Deletes the user's codes. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void revokeAll(UUID userId) {
    store.deleteAll(userId);
  }
}
