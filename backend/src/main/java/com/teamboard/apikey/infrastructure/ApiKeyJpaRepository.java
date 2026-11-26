package com.teamboard.apikey.infrastructure;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface ApiKeyJpaRepository extends Repository<ApiKeyEntity, UUID> {

  Optional<ApiKeyEntity> findByIdAndOrgId(UUID id, UUID orgId);

  Optional<ApiKeyEntity> findByPrefixAndOrgId(String prefix, UUID orgId);

  Page<ApiKeyEntity> findAllByOrgIdOrderByCreatedAtDescIdDesc(UUID orgId, Pageable pageable);

  /** The SECURITY DEFINER function from V6; see ApiKeyRepository#findOrgIdOfUsableKey. */
  @Query(value = "select api_key_org_id(:prefix)", nativeQuery = true)
  Optional<UUID> findOrgIdOfUsableKey(String prefix);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update ApiKeyEntity k set k.lastUsedAt = :usedAt where k.id = :id and k.orgId = :orgId")
  int recordUse(UUID id, UUID orgId, Instant usedAt);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update ApiKeyEntity k set k.revokedAt = :revokedAt"
          + " where k.id = :id and k.orgId = :orgId and k.revokedAt is null")
  int markRevoked(UUID id, UUID orgId, Instant revokedAt);
}
