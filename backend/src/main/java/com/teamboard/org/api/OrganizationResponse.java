package com.teamboard.org.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id organization id
 * @param name display name
 * @param slug URL handle
 * @param ownerId the owner's user id
 * @param createdAt creation time
 */
public record OrganizationResponse(
    UUID id, String name, String slug, UUID ownerId, Instant createdAt) {}
