package com.teamboard.project.infrastructure;

import com.teamboard.common.persistence.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code projects}. */
@Entity
@Table(name = "projects")
public class ProjectEntity extends TenantScopedEntity {

  @Id private UUID id;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(nullable = false, length = 2000)
  private String description;

  @Column(name = "created_by", nullable = false, updatable = false)
  private UUID createdBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "archived_at")
  private Instant archivedAt;

  protected ProjectEntity() {
    // Required by JPA.
  }

  ProjectEntity(UUID id, UUID orgId, UUID createdBy, Instant createdAt) {
    super(orgId);
    this.id = id;
    this.createdBy = createdBy;
    this.createdAt = createdAt;
  }

  UUID getId() {
    return id;
  }

  String getName() {
    return name;
  }

  String getDescription() {
    return description;
  }

  UUID getCreatedBy() {
    return createdBy;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  Instant getArchivedAt() {
    return archivedAt;
  }

  void update(String newName, String newDescription, Instant newArchivedAt, Instant at) {
    this.name = newName;
    this.description = newDescription;
    this.archivedAt = newArchivedAt;
    this.updatedAt = at;
  }
}
