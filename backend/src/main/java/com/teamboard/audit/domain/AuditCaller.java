package com.teamboard.audit.domain;

import java.util.Optional;
import java.util.UUID;

/**
 * Who made the request an audited event happened in, as the security context established it.
 *
 * @param userId the signed-in user (the impersonated one during impersonation), or for an API key
 *     the member it acts as; empty when unauthenticated
 * @param apiKeyId the API key, when one authenticated the request
 * @param impersonatorId the super-admin, during impersonation
 * @param ipAddress client address, when the event happened in a web request
 * @param userAgent client user agent, likewise
 */
public record AuditCaller(
    Optional<UUID> userId,
    Optional<UUID> apiKeyId,
    Optional<UUID> impersonatorId,
    Optional<String> ipAddress,
    Optional<String> userAgent) {}
