package com.teamboard.user.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of the {@code users} table. Never leaves the infrastructure layer. */
@Entity
@Table(name = "users")
public class UserEntity {

  @Id private UUID id;

  @Column(nullable = false, length = 254)
  private String email;

  @Column(name = "password_hash")
  private String passwordHash;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "email_verified_at")
  private Instant emailVerifiedAt;

  @Column(name = "failed_login_count", nullable = false)
  private int failedLoginCount;

  @Column(name = "locked_until")
  private Instant lockedUntil;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Column(name = "mfa_enabled", nullable = false)
  private boolean mfaEnabled;

  /** Plain base32 in memory; AES-256-GCM ciphertext in the column. */
  @Convert(converter = MfaSecretConverter.class)
  @Column(name = "mfa_secret")
  private String mfaSecret;

  @Column(name = "mfa_last_used_step")
  private Long mfaLastUsedStep;

  /** Read-only here: the runtime DB role has no INSERT/UPDATE grant on this column (V6). */
  @Column(name = "is_super_admin", insertable = false, updatable = false)
  private boolean superAdmin;

  @Version private long version;

  protected UserEntity() {
    // Required by JPA.
  }

  UserEntity(UUID id, Instant createdAt) {
    this.id = id;
    this.createdAt = createdAt;
  }

  UUID getId() {
    return id;
  }

  String getEmail() {
    return email;
  }

  void setEmail(String email) {
    this.email = email;
  }

  String getPasswordHash() {
    return passwordHash;
  }

  void setPasswordHash(String passwordHash) {
    this.passwordHash = passwordHash;
  }

  String getName() {
    return name;
  }

  void setName(String name) {
    this.name = name;
  }

  Instant getEmailVerifiedAt() {
    return emailVerifiedAt;
  }

  void setEmailVerifiedAt(Instant emailVerifiedAt) {
    this.emailVerifiedAt = emailVerifiedAt;
  }

  int getFailedLoginCount() {
    return failedLoginCount;
  }

  void setFailedLoginCount(int failedLoginCount) {
    this.failedLoginCount = failedLoginCount;
  }

  Instant getLockedUntil() {
    return lockedUntil;
  }

  void setLockedUntil(Instant lockedUntil) {
    this.lockedUntil = lockedUntil;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  boolean isMfaEnabled() {
    return mfaEnabled;
  }

  void setMfaEnabled(boolean mfaEnabled) {
    this.mfaEnabled = mfaEnabled;
  }

  String getMfaSecret() {
    return mfaSecret;
  }

  void setMfaSecret(String mfaSecret) {
    this.mfaSecret = mfaSecret;
  }

  Long getMfaLastUsedStep() {
    return mfaLastUsedStep;
  }

  void setMfaLastUsedStep(Long mfaLastUsedStep) {
    this.mfaLastUsedStep = mfaLastUsedStep;
  }

  boolean isSuperAdmin() {
    return superAdmin;
  }

  void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
