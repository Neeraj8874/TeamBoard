package com.teamboard.audit.api;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Query parameters of the audit-log endpoints; every one is optional.
 *
 * @param action exact action code, e.g. {@code MEMBER_ROLE_CHANGED}
 * @param actorUserId acting user
 * @param resourceType target type, e.g. {@code task}
 * @param resourceId target id
 * @param from inclusive lower bound (ISO-8601)
 * @param to exclusive upper bound (ISO-8601)
 */
public record AuditLogQuery(
    @Pattern(regexp = "^[A-Z][A-Z0-9_]{0,63}$") String action,
    UUID actorUserId,
    @Pattern(regexp = "^[a-z_]{1,64}$") String resourceType,
    @Size(max = 64) String resourceId,
    Instant from,
    Instant to) {}
