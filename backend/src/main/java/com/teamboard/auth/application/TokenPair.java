package com.teamboard.auth.application;

import java.util.UUID;

/**
 * What a login or refresh returns.
 *
 * @param sessionId the session ({@code sid}) both tokens belong to
 * @param accessToken short-lived JWT for API calls
 * @param refreshToken long-lived opaque token, delivered only as an HttpOnly cookie
 */
public record TokenPair(UUID sessionId, AccessToken accessToken, IssuedRefreshToken refreshToken) {}
