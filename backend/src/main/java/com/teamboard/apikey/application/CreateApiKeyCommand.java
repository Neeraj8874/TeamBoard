package com.teamboard.apikey.application;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * A request to create a key, as received.
 *
 * @param name label
 * @param scopes permission codes; validated by the service
 * @param expiresAt optional expiry, in the future
 */
public record CreateApiKeyCommand(String name, List<String> scopes, Optional<Instant> expiresAt) {

  public CreateApiKeyCommand {
    scopes = List.copyOf(scopes);
  }
}
