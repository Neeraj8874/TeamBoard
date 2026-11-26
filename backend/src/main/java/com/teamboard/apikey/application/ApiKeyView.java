package com.teamboard.apikey.application;

import com.teamboard.apikey.domain.ApiKey;
import com.teamboard.apikey.domain.ApiKeyStatus;
import com.teamboard.membership.domain.Permission;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * An API key as listed to org admins: never the secret or its hash.
 *
 * @param id identifier
 * @param name label
 * @param prefix public handle, so a leaked key can be matched to its entry
 * @param scopes permission codes, sorted
 * @param createdBy creator
 * @param createdAt creation time
 * @param lastUsedAt last use (to the minute)
 * @param expiresAt expiry
 * @param revokedAt revocation time
 * @param status state now
 */
public record ApiKeyView(
    UUID id,
    String name,
    String prefix,
    List<String> scopes,
    UUID createdBy,
    Instant createdAt,
    Optional<Instant> lastUsedAt,
    Optional<Instant> expiresAt,
    Optional<Instant> revokedAt,
    ApiKeyStatus status) {

  public ApiKeyView {
    scopes = List.copyOf(scopes);
  }

  static ApiKeyView of(ApiKey key, Instant now) {
    return new ApiKeyView(
        key.id(),
        key.name(),
        key.prefix(),
        key.scopes().stream().map(Permission::code).sorted().toList(),
        key.createdBy(),
        key.createdAt(),
        key.lastUsedAt(),
        key.expiresAt(),
        key.revokedAt(),
        key.statusAt(now));
  }
}
