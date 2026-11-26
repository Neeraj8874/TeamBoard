package com.teamboard.auth.application.oauth;

import java.util.UUID;

/**
 * A provider account waiting to be linked to an existing user, once that user proves it is them.
 *
 * @param userId the existing account with the provider's verified email
 * @param provider registration id
 * @param providerUserId the provider's stable user id
 * @param email the provider's verified address
 */
public record PendingLink(UUID userId, String provider, String providerUserId, String email) {

  @Override
  public String toString() {
    return "PendingLink[userId=" + userId + ", provider=" + provider + "]";
  }
}
