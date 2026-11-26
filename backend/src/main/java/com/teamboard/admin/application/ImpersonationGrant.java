package com.teamboard.admin.application;

import com.teamboard.auth.application.AccessToken;
import java.util.UUID;

/**
 * A started impersonation.
 *
 * @param impersonationId identifier (the token's {@code sid})
 * @param userId the impersonated user
 * @param accessToken the impersonation token
 */
public record ImpersonationGrant(UUID impersonationId, UUID userId, AccessToken accessToken) {}
