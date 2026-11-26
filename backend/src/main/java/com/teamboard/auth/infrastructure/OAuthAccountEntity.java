package com.teamboard.auth.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code oauth_accounts}. Immutable once inserted (no UPDATE grant). */
@Entity
@Table(name = "oauth_accounts")
public class OAuthAccountEntity {

  @Id private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, updatable = false, length = 32)
  private String provider;

  @Column(name = "provider_user_id", nullable = false, updatable = false)
  private String providerUserId;

  @Column(nullable = false, updatable = false, length = 254)
  private String email;

  @Column(name = "linked_at", nullable = false, updatable = false)
  private Instant linkedAt;

  protected OAuthAccountEntity() {
    // Required by JPA.
  }

  OAuthAccountEntity(
      UUID id,
      UUID userId,
      String provider,
      String providerUserId,
      String email,
      Instant linkedAt) {
    this.id = id;
    this.userId = userId;
    this.provider = provider;
    this.providerUserId = providerUserId;
    this.email = email;
    this.linkedAt = linkedAt;
  }

  UUID getId() {
    return id;
  }

  UUID getUserId() {
    return userId;
  }

  String getProvider() {
    return provider;
  }

  String getProviderUserId() {
    return providerUserId;
  }

  String getEmail() {
    return email;
  }

  Instant getLinkedAt() {
    return linkedAt;
  }
}
