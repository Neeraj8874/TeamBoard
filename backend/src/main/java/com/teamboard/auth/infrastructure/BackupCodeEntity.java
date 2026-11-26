package com.teamboard.auth.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code mfa_backup_codes}. Never leaves the infrastructure layer. */
@Entity
@Table(name = "mfa_backup_codes")
public class BackupCodeEntity {

  @Id private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(name = "code_hash", nullable = false, updatable = false, length = 64)
  private String codeHash;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "used_at")
  private Instant usedAt;

  protected BackupCodeEntity() {
    // Required by JPA.
  }

  BackupCodeEntity(UUID id, UUID userId, String codeHash, Instant createdAt) {
    this.id = id;
    this.userId = userId;
    this.codeHash = codeHash;
    this.createdAt = createdAt;
  }

  Instant getUsedAt() {
    return usedAt;
  }
}
