package com.teamboard.auth.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * A single-use, expiring secret sent by email. Only its SHA-256 hash is stored.
 *
 * @param id identifier
 * @param userId the user the link was sent to
 * @param type what the token may be used for
 * @param tokenHash SHA-256 hex of the token value
 * @param createdAt issue time
 * @param expiresAt end of validity
 * @param usedAt when it was consumed or superseded
 * @param newEmail for {@link VerificationTokenType#EMAIL_CHANGE} only: the address being confirmed
 */
public record VerificationToken(
    UUID id,
    UUID userId,
    VerificationTokenType type,
    String tokenHash,
    Instant createdAt,
    Instant expiresAt,
    Optional<Instant> usedAt,
    Optional<String> newEmail) {

  public VerificationToken {
    boolean emailChange = type == VerificationTokenType.EMAIL_CHANGE;
    if (emailChange != newEmail.isPresent()) {
      throw new IllegalArgumentException("Exactly the email-change tokens carry a new address");
    }
  }

  /** A fresh, unused token. */
  public static VerificationToken issue(
      UUID id,
      UUID userId,
      VerificationTokenType type,
      String tokenHash,
      Instant now,
      Instant expiry) {
    return new VerificationToken(
        id, userId, type, tokenHash, now, expiry, Optional.empty(), Optional.empty());
  }

  /** A fresh token confirming that the user controls {@code newEmail}. */
  public static VerificationToken issueEmailChange(
      UUID id, UUID userId, String newEmail, String tokenHash, Instant now, Instant expiry) {
    return new VerificationToken(
        id,
        userId,
        VerificationTokenType.EMAIL_CHANGE,
        tokenHash,
        now,
        expiry,
        Optional.empty(),
        Optional.of(newEmail));
  }

  /** Whether the token may be consumed now for {@code purpose}. */
  public boolean isUsableFor(VerificationTokenType purpose, Instant now) {
    return type == purpose && usedAt.isEmpty() && now.isBefore(expiresAt);
  }

  /** This token, consumed. */
  public VerificationToken markUsed(Instant now) {
    return new VerificationToken(
        id, userId, type, tokenHash, createdAt, expiresAt, Optional.of(now), newEmail);
  }
}
