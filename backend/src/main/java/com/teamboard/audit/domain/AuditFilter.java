package com.teamboard.audit.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Optional criteria for searching the audit log; all present criteria must match.
 *
 * @param action exact action code
 * @param actorUserId acting user
 * @param resourceType target type
 * @param resourceId target id
 * @param from inclusive lower bound on {@code createdAt}
 * @param to exclusive upper bound on {@code createdAt}
 */
public record AuditFilter(
    Optional<String> action,
    Optional<UUID> actorUserId,
    Optional<String> resourceType,
    Optional<String> resourceId,
    Optional<Instant> from,
    Optional<Instant> to) {}
