package com.teamboard.auth.application;

import com.teamboard.auth.domain.RefreshToken;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Persistence port for refresh tokens. Lookups are by hash; raw values are never stored. */
public interface RefreshTokenStore {

  void add(RefreshToken token);

  void update(RefreshToken token);

  /**
   * Finds a token by hash and locks its row, so two concurrent refreshes with the same token are
   * serialised: the second one sees the first one's rotation and is treated as reuse.
   */
  Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

  /** The current (unrevoked, unexpired) token of each of the user's sessions. */
  Page<RefreshToken> findActiveByUser(UUID userId, Instant now, Pageable pageable);

  /** Whether {@code familyId} is an active session of {@code userId}. */
  boolean isActiveSessionOf(UUID userId, UUID familyId, Instant now);

  /** Revokes every unrevoked token of the family. */
  void revokeFamily(UUID familyId, Instant now);

  /** Revokes every unrevoked token of the user and returns the affected session ids. */
  List<UUID> revokeAllOfUser(UUID userId, Instant now);

  /** Like {@link #revokeAllOfUser}, but keeps the session {@code keptFamilyId}. */
  List<UUID> revokeAllOfUserExcept(UUID userId, UUID keptFamilyId, Instant now);

  /** Deletes tokens that expired before {@code cutoff}; returns how many. */
  int deleteExpiredBefore(Instant cutoff);
}
