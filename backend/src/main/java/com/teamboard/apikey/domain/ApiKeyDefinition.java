package com.teamboard.apikey.domain;

import com.teamboard.membership.domain.Permission;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/**
 * What the creator asks for when making a key.
 *
 * @param name label
 * @param scopes validated scopes ({@link ApiKeyScopes#parse})
 * @param expiresAt optional expiry
 */
public record ApiKeyDefinition(String name, Set<Permission> scopes, Optional<Instant> expiresAt) {

  public ApiKeyDefinition {
    scopes = Set.copyOf(scopes);
  }
}
