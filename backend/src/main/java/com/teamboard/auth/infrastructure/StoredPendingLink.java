package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.oauth.PendingLink;
import java.util.Optional;
import java.util.UUID;

/** JSON shape of a {@link PendingLink} in Redis. */
record StoredPendingLink(UUID userId, String provider, String providerUserId, String email) {

  static StoredPendingLink of(PendingLink link) {
    return new StoredPendingLink(
        link.userId(), link.provider(), link.providerUserId(), link.email());
  }

  static StoredPendingLink orNull(Optional<PendingLink> link) {
    return link.map(StoredPendingLink::of).orElse(null);
  }

  PendingLink toDomain() {
    return new PendingLink(userId, provider, providerUserId, email);
  }
}
