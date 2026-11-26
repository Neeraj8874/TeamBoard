package com.teamboard.auth.api;

import java.time.Instant;

/**
 * @param provider registration id
 * @param email the provider's address when it was linked
 * @param linkedAt when it was linked
 */
public record OAuthAccountResponse(String provider, String email, Instant linkedAt) {}
