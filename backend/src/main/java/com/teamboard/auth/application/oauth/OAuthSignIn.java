package com.teamboard.auth.application.oauth;

import java.util.Optional;
import java.util.UUID;

/**
 * How a provider identity resolved.
 *
 * @param userId the account it signs in as (or would, once linked)
 * @param linkRequired present when that account still has to confirm the link
 */
public record OAuthSignIn(UUID userId, Optional<PendingLink> linkRequired) {

  static OAuthSignIn signedIn(UUID userId) {
    return new OAuthSignIn(userId, Optional.empty());
  }

  static OAuthSignIn linkRequired(PendingLink link) {
    return new OAuthSignIn(link.userId(), Optional.of(link));
  }
}
