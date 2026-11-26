package com.teamboard.project.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * A project inside one organization.
 *
 * @param id identifier
 * @param orgId owning tenant
 * @param name display name
 * @param description free text (may be empty)
 * @param createdBy creator
 * @param createdAt creation time
 * @param archivedAt when it was archived
 */
public record Project(
    UUID id,
    UUID orgId,
    String name,
    String description,
    UUID createdBy,
    Instant createdAt,
    Optional<Instant> archivedAt) {

  public static Project create(
      UUID id, UUID orgId, String name, String description, UUID createdBy, Instant now) {
    return new Project(id, orgId, name.strip(), description, createdBy, now, Optional.empty());
  }

  /** Applies an edit; archiving keeps the first archive time, unarchiving clears it. */
  public Project edit(String newName, String newDescription, boolean archived, Instant now) {
    Optional<Instant> archive = archived ? archivedAt.or(() -> Optional.of(now)) : Optional.empty();
    return new Project(id, orgId, newName.strip(), newDescription, createdBy, createdAt, archive);
  }

  public boolean isArchived() {
    return archivedAt.isPresent();
  }
}
