package com.teamboard.membership.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param userId user id
 * @param name display name
 * @param email email address
 * @param role role in the organization
 * @param joinedAt when they joined
 */
public record MemberResponse(
    UUID userId, String name, String email, String role, Instant joinedAt) {}
