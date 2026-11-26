package com.teamboard.org.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Renames an organization. Ownership moves only through the transfer flow (Phase 3).
 *
 * @param name new display name
 */
public record UpdateOrganizationRequest(
    @NotBlank @Size(max = 100) @Pattern(regexp = "^[^\\p{Cntrl}]+$") String name) {}
