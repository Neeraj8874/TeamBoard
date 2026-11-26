package com.teamboard.auth.api;

import java.time.Instant;
import java.util.UUID;

/**
 * One active session on the sessions page.
 *
 * @param id session id
 * @param ipAddress IP address of the last sign-in or refresh
 * @param userAgent device / browser of the last sign-in or refresh
 * @param signedInAt when the session started
 * @param lastActiveAt last sign-in or refresh
 * @param current whether this is the session making the request
 */
public record SessionResponse(
    UUID id,
    String ipAddress,
    String userAgent,
    Instant signedInAt,
    Instant lastActiveAt,
    boolean current) {}
