package com.teamboard.auth.domain.oauth;

import java.time.Instant;
import java.util.UUID;

/**
 * A provider account linked to a user: signing in at {@code provider} as {@code providerUserId}
 * signs in as {@code userId}.
 *
 * @param id identifier
 * @param userId the TeamBoard user
 * @param provider registration id, e.g. {@code google}
 * @param providerUserId the provider's stable subject ({@code sub}, GitHub's numeric id); never the
 *     email, which can change hands at the provider
 * @param email the provider's verified address when the link was made (display only)
 * @param linkedAt when the link was made
 */
public record OAuthAccount(
    UUID id, UUID userId, String provider, String providerUserId, String email, Instant linkedAt) {}
