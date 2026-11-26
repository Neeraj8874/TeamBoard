package com.teamboard.auth.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code refresh_tokens}. Never leaves the infrastructure layer. */
@Entity
@Table(name = "refresh_tokens")
public class RefreshTokenEntity {

  @Id private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(name = "family_id", nullable = false, updatable = false)
  private UUID familyId;

  @Column(name = "token_hash", nullable = false, updatable = false, length = 64)
  private String tokenHash;

  @Column(name = "ip_address", nullable = false, updatable = false, length = 45)
  private String ipAddress;

  @Column(name = "user_agent", nullable = false, updatable = false)
  private String userAgent;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "session_started_at", nullable = false, updatable = false)
  private Instant sessionStartedAt;

  @Column(name = "last_used_at")
  private Instant lastUsedAt;

  @Column(name = "expires_at", nullable = false, updatable = false)
  private Instant expiresAt;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Column(name = "replaced_by")
  private UUID replacedBy;

  protected RefreshTokenEntity() {
    // Required by JPA.
  }

  RefreshTokenEntity(Snapshot snapshot) {
    this.id = snapshot.id();
    this.userId = snapshot.userId();
    this.familyId = snapshot.familyId();
    this.tokenHash = snapshot.tokenHash();
    this.ipAddress = snapshot.ipAddress();
    this.userAgent = snapshot.userAgent();
    this.createdAt = snapshot.createdAt();
    this.sessionStartedAt = snapshot.sessionStartedAt();
    this.expiresAt = snapshot.expiresAt();
  }

  /**
   * The columns fixed at insert time.
   *
   * @param id id
   * @param userId owner
   * @param familyId session id
   * @param tokenHash SHA-256 hex
   * @param ipAddress client address
   * @param userAgent client user agent
   * @param createdAt issue time
   * @param sessionStartedAt login time of the family
   * @param expiresAt expiry
   */
  record Snapshot(
      UUID id,
      UUID userId,
      UUID familyId,
      String tokenHash,
      String ipAddress,
      String userAgent,
      Instant createdAt,
      Instant sessionStartedAt,
      Instant expiresAt) {}

  UUID getId() {
    return id;
  }

  UUID getUserId() {
    return userId;
  }

  UUID getFamilyId() {
    return familyId;
  }

  String getTokenHash() {
    return tokenHash;
  }

  String getIpAddress() {
    return ipAddress;
  }

  String getUserAgent() {
    return userAgent;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  Instant getSessionStartedAt() {
    return sessionStartedAt;
  }

  Instant getExpiresAt() {
    return expiresAt;
  }

  Instant getRevokedAt() {
    return revokedAt;
  }

  UUID getReplacedBy() {
    return replacedBy;
  }

  /** Records the rotation (or revocation) of this token. */
  void revoke(Instant at, UUID successor) {
    this.revokedAt = at;
    this.lastUsedAt = at;
    this.replacedBy = successor;
  }
}
