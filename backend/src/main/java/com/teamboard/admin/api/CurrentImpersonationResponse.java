package com.teamboard.admin.api;

import java.time.Instant;
import java.util.UUID;

/**
 * The impersonation the caller's token belongs to: what the SPA's banner shows.
 *
 * @param userId the impersonated user
 * @param userEmail their address
 * @param impersonatorId the super-admin
 * @param impersonatorEmail the super-admin's address
 * @param expiresAt hard end
 */
public record CurrentImpersonationResponse(
    UUID userId,
    String userEmail,
    UUID impersonatorId,
    String impersonatorEmail,
    Instant expiresAt) {}
