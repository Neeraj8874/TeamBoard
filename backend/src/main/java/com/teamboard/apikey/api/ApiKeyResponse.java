package com.teamboard.apikey.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * An API key as listed; never its secret.
 *
 * @param id identifier
 * @param name label
 * @param prefix public handle ({@code tb_live_<prefix>_...})
 * @param scopes permission codes
 * @param createdBy the member the key acts as
 * @param createdAt creation time
 * @param lastUsedAt last use, to the minute; null if never used
 * @param expiresAt expiry; null if none
 * @param revokedAt revocation time; null if not revoked
 * @param status ACTIVE, EXPIRED or REVOKED
 */
public record ApiKeyResponse(
    UUID id,
    String name,
    String prefix,
    List<String> scopes,
    UUID createdBy,
    Instant createdAt,
    @Nullable Instant lastUsedAt,
    @Nullable Instant expiresAt,
    @Nullable Instant revokedAt,
    String status) {

  public ApiKeyResponse {
    scopes = List.copyOf(scopes);
  }
}
