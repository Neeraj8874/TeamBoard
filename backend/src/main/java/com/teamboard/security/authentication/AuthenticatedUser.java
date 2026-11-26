package com.teamboard.security.authentication;

import java.io.Serializable;
import java.util.UUID;

/**
 * The principal of every request authenticated with an access token. Inject it with
 * {@code @AuthenticationPrincipal AuthenticatedUser user}.
 *
 * @param userId the {@code sub} claim
 * @param sessionId the {@code sid} claim
 */
public record AuthenticatedUser(UUID userId, UUID sessionId) implements Serializable {}
