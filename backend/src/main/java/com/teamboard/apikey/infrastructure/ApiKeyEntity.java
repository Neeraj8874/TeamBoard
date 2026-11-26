package com.teamboard.apikey.infrastructure;

import com.teamboard.common.persistence.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * JPA mapping of {@code api_keys}. Everything but usage and revocation is fixed at creation (the
 * runtime role may only update those two columns).
 */
@Entity
@Table(name = "api_keys")
public class ApiKeyEntity extends TenantScopedEntity {

  @Id private UUID id;

  @Column(nullable = false, updatable = false, length = 100)
  private String name;

  @Column(nullable = false, updatable = false, length = 16)
  private String prefix;

  @Column(name = "key_hash", nullable = false, updatable = false, length = 64)
  private String keyHash;

  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(nullable = false, updatable = false, columnDefinition = "text[]")
  private String[] scopes;

  @Column(name = "created_by", nullable = false, updatable = false)
  private UUID createdBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "last_used_at")
  private Instant lastUsedAt;

  @Column(name = "expires_at", updatable = false)
  private Instant expiresAt;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  protected ApiKeyEntity() {
    // Required by JPA.
  }

  ApiKeyEntity(UUID id, UUID orgId, String name, String prefix, String keyHash) {
    super(orgId);
    this.id = id;
    this.name = name;
    this.prefix = prefix;
    this.keyHash = keyHash;
  }

  void issued(String[] grantedScopes, UUID creator, Instant created, Instant expiry) {
    this.scopes = grantedScopes.clone();
    this.createdBy = creator;
    this.createdAt = created;
    this.expiresAt = expiry;
  }

  UUID getId() {
    return id;
  }

  String getName() {
    return name;
  }

  String getPrefix() {
    return prefix;
  }

  String getKeyHash() {
    return keyHash;
  }

  String[] getScopes() {
    return scopes.clone();
  }

  UUID getCreatedBy() {
    return createdBy;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  Instant getLastUsedAt() {
    return lastUsedAt;
  }

  Instant getExpiresAt() {
    return expiresAt;
  }

  Instant getRevokedAt() {
    return revokedAt;
  }
}
