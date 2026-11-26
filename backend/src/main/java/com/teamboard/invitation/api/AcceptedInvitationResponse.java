package com.teamboard.invitation.api;

import java.util.UUID;

/**
 * @param orgId the organization joined
 * @param role the role received
 */
public record AcceptedInvitationResponse(UUID orgId, String role) {}
