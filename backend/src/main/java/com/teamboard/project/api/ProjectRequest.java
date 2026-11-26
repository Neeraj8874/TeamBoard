package com.teamboard.project.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Create or update a project. No {@code orgId} or {@code createdBy}: those come from the path and
 * the authenticated caller.
 *
 * @param name display name
 * @param description description (may be empty)
 * @param archived whether the project is archived (ignored on create)
 */
public record ProjectRequest(
    @NotBlank @Size(max = 100) String name,
    @NotNull @Size(max = 2000) String description,
    boolean archived) {}
