package com.teamboard.org.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Only the name binds. Owner, slug and id are decided by the server.
 *
 * @param name display name
 */
public record CreateOrganizationRequest(
    @NotBlank @Size(max = 100) @Pattern(regexp = "^[^\\p{Cntrl}]+$") String name) {}
