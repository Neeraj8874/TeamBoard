package com.teamboard.org.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code organizations}. The row is the tenant itself, so it has no org_id. */
@Entity
@Table(name = "organizations")
public class OrganizationEntity {

  @Id private UUID id;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(nullable = false, updatable = false, length = 64)
  private String slug;

  @Column(name = "owner_id", nullable = false)
  private UUID ownerId;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected OrganizationEntity() {
    // Required by JPA.
  }

  OrganizationEntity(UUID id, String slug, Instant createdAt) {
    this.id = id;
    this.slug = slug;
    this.createdAt = createdAt;
  }

  UUID getId() {
    return id;
  }

  String getName() {
    return name;
  }

  String getSlug() {
    return slug;
  }

  UUID getOwnerId() {
    return ownerId;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  void update(String newName, UUID newOwnerId, Instant at) {
    this.name = newName;
    this.ownerId = newOwnerId;
    this.updatedAt = at;
  }
}
