package com.teamboard.auth.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * One opaque refresh token. Tokens issued from the same login form a <em>family</em>; the family id
 * is the session id ({@code sid}) carried by every access token of that session.
 *
 * <p>Only the SHA-256 hash of the token value is stored. Rotation revokes the presented token and
 * records its successor, which is what makes reuse detectable: a token that is revoked <em>and</em>
 * has a successor has been used before.
 *
 * @param id identifier
 * @param userId owner
 * @param familyId session id; equal to the id of the first token in the family
 * @param tokenHash SHA-256 hex of the token value
 * @param origin client that received this token
 * @param createdAt issue time (the session's "last active" time while this token is current)
 * @param sessionStartedAt time of the login that started the family
 * @param expiresAt end of validity
 * @param revokedAt when it was rotated away or revoked
 * @param replacedBy successor token, set by rotation
 */
public record RefreshToken(
    UUID id,
    UUID userId,
    UUID familyId,
    String tokenHash,
    SessionOrigin origin,
    Instant createdAt,
    Instant sessionStartedAt,
    Instant expiresAt,
    Optional<Instant> revokedAt,
    Optional<UUID> replacedBy) {

  /** The first token of a new session. */
  public static RefreshToken startSession(
      UUID id, UUID userId, String tokenHash, SessionOrigin origin, Instant now, Instant expiry) {
    return new RefreshToken(
        id, userId, id, tokenHash, origin, now, now, expiry, Optional.empty(), Optional.empty());
  }

  /** The successor of this token, in the same family, carrying the latest client origin. */
  public RefreshToken successor(
      UUID successorId,
      String successorHash,
      SessionOrigin newOrigin,
      Instant now,
      Instant expiry) {
    return new RefreshToken(
        successorId,
        userId,
        familyId,
        successorHash,
        newOrigin,
        now,
        sessionStartedAt,
        expiry,
        Optional.empty(),
        Optional.empty());
  }

  /** This token, revoked by rotation to {@code successor}. */
  public RefreshToken rotatedTo(UUID successorId, Instant now) {
    return new RefreshToken(
        id,
        userId,
        familyId,
        tokenHash,
        origin,
        createdAt,
        sessionStartedAt,
        expiresAt,
        Optional.of(now),
        Optional.of(successorId));
  }

  public boolean isRevoked() {
    return revokedAt.isPresent();
  }

  /** Revoked because it was exchanged for a successor: presenting it again is reuse. */
  public boolean wasRotated() {
    return replacedBy.isPresent();
  }

  public boolean isExpiredAt(Instant now) {
    return !now.isBefore(expiresAt);
  }
}
