package com.teamboard.org.api;

import java.util.UUID;

/**
 * An entry of "my organizations" (the org switcher).
 *
 * @param id organization id
 * @param name display name
 * @param slug URL handle
 * @param role the caller's role there
 */
public record MyOrganizationResponse(UUID id, String name, String slug, String role) {}
