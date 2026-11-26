package com.teamboard.org.domain;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * A tenant. Every tenant-owned row carries its id as {@code org_id}.
 *
 * @param id identifier (the tenant id)
 * @param name display name
 * @param slug URL-friendly, globally unique handle
 * @param ownerId the single OWNER
 * @param createdAt creation time
 */
public record Organization(UUID id, String name, String slug, UUID ownerId, Instant createdAt) {

  static final int MAX_SLUG_BASE_LENGTH = 40;

  /**
   * A new organization. The slug is derived from the name plus a random suffix, so it is unique
   * without revealing whether a name is already taken by another tenant.
   */
  public static Organization create(
      UUID id, String name, UUID ownerId, Instant now, String randomSuffix) {
    return new Organization(id, name.strip(), slugOf(name) + '-' + randomSuffix, ownerId, now);
  }

  public Organization rename(String newName) {
    return new Organization(id, newName.strip(), slug, ownerId, createdAt);
  }

  /** This organization, owned by {@code newOwnerId}. */
  public Organization transferTo(UUID newOwnerId) {
    return new Organization(id, name, slug, newOwnerId, createdAt);
  }

  static String slugOf(String name) {
    String base =
        name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    if (base.isEmpty()) {
      return "org";
    }
    return base.length() > MAX_SLUG_BASE_LENGTH ? base.substring(0, MAX_SLUG_BASE_LENGTH) : base;
  }
}
