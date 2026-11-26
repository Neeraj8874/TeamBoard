package com.teamboard.auth.application;

import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Persistence port for emailed single-use tokens. */
public interface VerificationTokenStore {

  void add(VerificationToken token);

  void update(VerificationToken token);

  /** Finds a token by hash and locks its row, so it can be consumed exactly once. */
  Optional<VerificationToken> findByTokenHashForUpdate(String tokenHash);

  /** Marks every unused token of this type for the user as used (superseded). */
  void invalidateOutstanding(UUID userId, VerificationTokenType type, Instant now);

  /** Deletes tokens that expired before {@code cutoff}; returns how many. */
  int deleteExpiredBefore(Instant cutoff);
}
