package com.teamboard.auth.application.oauth;

import java.time.Duration;
import java.util.Optional;

/**
 * Short-lived, single-use secrets of the OAuth flow. Raw values go to the client; only their hashes
 * are stored.
 */
public interface OAuthGrantStore {

  /**
   * Stores {@code grant} behind a fresh one-time code.
   *
   * @param bindingHash SHA-256 of the browser-binding cookie set alongside the redirect
   * @return the raw code for the redirect URL
   */
  String issueHandoff(HandoffGrant grant, String bindingHash, Duration ttl);

  /**
   * Removes and returns the grant if {@code bindingHash} matches. The code is gone afterwards in
   * every case, so a stolen code tried without the cookie is burnt, not left for a retry.
   */
  Optional<HandoffGrant> redeemHandoff(String code, String bindingHash);

  /** Stores {@code link} behind a fresh token. */
  String issueLink(PendingLink link, Duration ttl);

  /** The pending link while it is unexpired and unused. */
  Optional<PendingLink> findLink(String token);

  /** Removes the link token; {@code true} only for the one caller that actually removed it. */
  boolean consumeLink(String token);
}
