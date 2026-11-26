package com.teamboard.auth.domain;

/**
 * Where a session was last used from, shown on the sessions page.
 *
 * @param ipAddress client IP address
 * @param userAgent client user agent
 */
public record SessionOrigin(String ipAddress, String userAgent) {}
