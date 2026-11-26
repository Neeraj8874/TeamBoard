package com.teamboard.auth.application;

import java.util.UUID;

/**
 * Signs access tokens. The token proves identity and session only ({@code sub}, {@code sid}); it
 * carries no roles or permissions, which are resolved from the database on every request.
 */
public interface AccessTokenIssuer {

  /** Issues an access token for {@code userId} in session {@code sessionId}. */
  AccessToken issue(UUID userId, UUID sessionId);
}
