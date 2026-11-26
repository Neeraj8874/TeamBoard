package com.teamboard.admin.application;

import java.time.Instant;
import java.util.UUID;

/**
 * One impersonation.
 *
 * @param id identifier; also the {@code sid} of its token, so ending it uses the session deny-list
 * @param userId the impersonated user
 * @param impersonatorId the super-admin
 * @param impersonatorSessionId the super-admin's own session; ending it ends the impersonation
 * @param expiresAt hard end
 */
public record Impersonation(
    UUID id, UUID userId, UUID impersonatorId, UUID impersonatorSessionId, Instant expiresAt) {}
