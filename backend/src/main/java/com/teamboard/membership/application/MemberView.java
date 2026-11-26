package com.teamboard.membership.application;

import com.teamboard.membership.domain.Role;
import java.time.Instant;
import java.util.UUID;

/**
 * A member as listed on the members page.
 *
 * @param userId user id
 * @param name display name
 * @param email email address (visible to fellow members only)
 * @param role role in the org
 * @param joinedAt when they joined
 */
public record MemberView(UUID userId, String name, String email, Role role, Instant joinedAt) {}
