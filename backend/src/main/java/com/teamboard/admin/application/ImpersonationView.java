package com.teamboard.admin.application;

import java.time.Instant;
import java.util.UUID;

/**
 * The impersonation the current token belongs to, for the SPA's banner.
 *
 * @param userId the impersonated user
 * @param userEmail their address
 * @param impersonatorId the super-admin
 * @param impersonatorEmail the super-admin's address
 * @param expiresAt when the impersonation ends at the latest
 */
public record ImpersonationView(
    UUID userId,
    String userEmail,
    UUID impersonatorId,
    String impersonatorEmail,
    Instant expiresAt) {}
