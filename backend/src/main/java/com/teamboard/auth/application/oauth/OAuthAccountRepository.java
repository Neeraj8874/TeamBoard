package com.teamboard.auth.application.oauth;

import com.teamboard.auth.domain.oauth.OAuthAccount;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence port for linked provider accounts. */
public interface OAuthAccountRepository {

  Optional<OAuthAccount> findByProviderSubject(String provider, String providerUserId);

  /** The user's links, by provider. */
  List<OAuthAccount> findAllOf(UUID userId);

  /**
   * Inserts and flushes, so a unique-constraint conflict surfaces here.
   *
   * @throws org.springframework.dao.DataIntegrityViolationException if the provider account or the
   *     user's link for that provider already exists
   */
  void add(OAuthAccount account);

  /** Deletes the user's link at {@code provider}; whether there was one. */
  boolean remove(UUID userId, String provider);
}
