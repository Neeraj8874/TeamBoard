package com.teamboard.invitation.application;

import com.teamboard.membership.domain.Role;
import java.util.UUID;

/**
 * The outcome of accepting an invitation.
 *
 * @param orgId the organization joined
 * @param role the role received
 */
public record AcceptedInvitation(UUID orgId, Role role) {}
