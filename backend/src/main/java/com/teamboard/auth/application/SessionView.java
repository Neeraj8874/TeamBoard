package com.teamboard.auth.application;

import java.time.Instant;
import java.util.UUID;

/**
 * One active session, as listed on the sessions page.
 *
 * @param id session id ({@code sid})
 * @param ipAddress IP address of the last refresh or login
 * @param userAgent user agent of the last refresh or login
 * @param signedInAt time of the login that started the session
 * @param lastActiveAt time of the last refresh or login
 * @param current whether this is the session making the request
 */
public record SessionView(
    UUID id,
    String ipAddress,
    String userAgent,
    Instant signedInAt,
    Instant lastActiveAt,
    boolean current) {}
