package com.teamboard.apikey.domain;

import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.membership.domain.Permission;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * An org-scoped API key. Immutable; state changes return a new instance.
 *
 * @param id identifier
 * @param orgId the only org the key can act in
 * @param name label chosen by its creator
 * @param prefix public lookup handle ({@link ApiKeyCredential#prefix()})
 * @param keyHash SHA-256 (hex) of the full key; the key itself is never stored
 * @param scopes what the key may do, within its creator's current role
 * @param createdBy the member the key acts as
 * @param createdAt creation time
 * @param lastUsedAt last successful authentication, updated at most once per {@code
 *     USAGE_RECORDING_INTERVAL}
 * @param expiresAt optional expiry
 * @param revokedAt when it was revoked, if it was
 */
public record ApiKey(
    UUID id,
    UUID orgId,
    String name,
    String prefix,
    String keyHash,
    Set<Permission> scopes,
    UUID createdBy,
    Instant createdAt,
    Optional<Instant> lastUsedAt,
    Optional<Instant> expiresAt,
    Optional<Instant> revokedAt) {

  /** Usage is tracked to the minute; writing on every request would turn reads into writes. */
  public static final Duration USAGE_RECORDING_INTERVAL = Duration.ofMinutes(1);

  public ApiKey {
    scopes = Set.copyOf(scopes);
  }

  /** A new key for {@code credential}; only its hash is kept. */
  public static ApiKey issue(
      UUID id,
      UUID orgId,
      ApiKeyDefinition definition,
      ApiKeyCredential credential,
      UUID createdBy,
      Instant now) {
    return new ApiKey(
        id,
        orgId,
        definition.name(),
        credential.prefix(),
        credential.hash(),
        definition.scopes(),
        createdBy,
        now,
        Optional.empty(),
        definition.expiresAt(),
        Optional.empty());
  }

  public ApiKeyStatus statusAt(Instant now) {
    if (revokedAt.isPresent()) {
      return ApiKeyStatus.REVOKED;
    }
    if (expiresAt.filter(expiry -> !now.isBefore(expiry)).isPresent()) {
      return ApiKeyStatus.EXPIRED;
    }
    return ApiKeyStatus.ACTIVE;
  }

  /** Whether {@code credential} is this key and the key may be used at {@code now}. */
  public boolean authenticates(ApiKeyCredential credential, Instant now) {
    boolean matches = TokenHashing.digestsMatch(keyHash, credential.hash());
    return matches && prefix.equals(credential.prefix()) && statusAt(now) == ApiKeyStatus.ACTIVE;
  }

  /** Whether a use at {@code now} should be written back. */
  public boolean isUsageStaleAt(Instant now) {
    return lastUsedAt.filter(last -> last.plus(USAGE_RECORDING_INTERVAL).isAfter(now)).isEmpty();
  }

  /** Revokes the key; revoking twice keeps the original time. */
  public ApiKey revoke(Instant now) {
    if (revokedAt.isPresent()) {
      return this;
    }
    return new ApiKey(
        id,
        orgId,
        name,
        prefix,
        keyHash,
        scopes,
        createdBy,
        createdAt,
        lastUsedAt,
        expiresAt,
        Optional.of(now));
  }
}
