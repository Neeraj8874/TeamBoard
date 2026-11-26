package com.teamboard.membership.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * A user's membership in an organization.
 *
 * @param id identifier
 * @param orgId organization
 * @param userId member
 * @param role role in this organization
 * @param joinedAt when the membership started
 */
public record Membership(UUID id, UUID orgId, UUID userId, Role role, Instant joinedAt) {}
