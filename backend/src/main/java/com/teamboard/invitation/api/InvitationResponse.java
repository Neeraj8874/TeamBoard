package com.teamboard.invitation.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id identifier
 * @param email invited address
 * @param role role offered
 * @param status PENDING, ACCEPTED, REVOKED or EXPIRED
 * @param invitedBy who sent it
 * @param createdAt when it was sent
 * @param expiresAt end of validity
 */
public record InvitationResponse(
    UUID id,
    String email,
    String role,
    String status,
    UUID invitedBy,
    Instant createdAt,
    Instant expiresAt) {}
