package com.teamboard.apikey.application;

import com.teamboard.apikey.domain.ApiKey;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Persistence port for {@link ApiKey}. Every lookup names the org, except the definer lookup. */
public interface ApiKeyRepository {

  void add(ApiKey key);

  Optional<ApiKey> findByIdAndOrgId(UUID id, UUID orgId);

  Optional<ApiKey> findByPrefixAndOrgId(String prefix, UUID orgId);

  /** Newest first. */
  Page<ApiKey> findAllByOrgId(UUID orgId, Pageable pageable);

  /**
   * The org of the usable (unrevoked, unexpired) key with this prefix. Runs the {@code
   * api_key_org_id} SECURITY DEFINER function: the caller has no tenant yet, so RLS hides every
   * key. Reveals nothing but an org id, and only to someone who already holds the prefix.
   */
  Optional<UUID> findOrgIdOfUsableKey(String prefix);

  void recordUse(UUID id, UUID orgId, Instant usedAt);

  void markRevoked(UUID id, UUID orgId, Instant revokedAt);
}
