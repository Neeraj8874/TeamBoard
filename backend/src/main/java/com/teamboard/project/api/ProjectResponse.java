package com.teamboard.project.api;

import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * @param id project id
 * @param name display name
 * @param description description
 * @param createdBy creator's user id
 * @param createdAt creation time
 * @param archivedAt archive time, or null
 */
public record ProjectResponse(
    UUID id,
    String name,
    String description,
    UUID createdBy,
    Instant createdAt,
    @Nullable Instant archivedAt) {}
