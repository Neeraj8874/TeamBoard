package com.teamboard.auth.infrastructure;

import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code verification_tokens}. Never leaves the infrastructure layer. */
@Entity
@Table(name = "verification_tokens")
public class VerificationTokenEntity {

  @Id private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false, length = 32)
  private VerificationTokenType type;

  @Column(name = "token_hash", nullable = false, updatable = false, length = 64)
  private String tokenHash;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "expires_at", nullable = false, updatable = false)
  private Instant expiresAt;

  @Column(name = "used_at")
  private Instant usedAt;

  @Column(name = "new_email", updatable = false, length = 254)
  private String newEmail;

  protected VerificationTokenEntity() {
    // Required by JPA.
  }

  /** A row for a newly issued token. */
  VerificationTokenEntity(VerificationToken token) {
    this.id = token.id();
    this.userId = token.userId();
    this.type = token.type();
    this.tokenHash = token.tokenHash();
    this.createdAt = token.createdAt();
    this.expiresAt = token.expiresAt();
    this.newEmail = token.newEmail().orElse(null);
  }

  UUID getId() {
    return id;
  }

  UUID getUserId() {
    return userId;
  }

  VerificationTokenType getType() {
    return type;
  }

  String getTokenHash() {
    return tokenHash;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  Instant getExpiresAt() {
    return expiresAt;
  }

  Instant getUsedAt() {
    return usedAt;
  }

  String getNewEmail() {
    return newEmail;
  }

  void markUsed(Instant at) {
    this.usedAt = at;
  }
}
