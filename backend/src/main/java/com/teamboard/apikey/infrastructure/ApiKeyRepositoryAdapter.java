package com.teamboard.apikey.infrastructure;

import com.teamboard.apikey.application.ApiKeyRepository;
import com.teamboard.apikey.domain.ApiKey;
import com.teamboard.membership.domain.Permission;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
class ApiKeyRepositoryAdapter implements ApiKeyRepository {

  private final ApiKeyJpaRepository jpa;
  private final EntityManager entityManager;

  ApiKeyRepositoryAdapter(ApiKeyJpaRepository jpa, EntityManager entityManager) {
    this.jpa = jpa;
    this.entityManager = entityManager;
  }

  @Override
  public void add(ApiKey key) {
    ApiKeyEntity entity =
        new ApiKeyEntity(key.id(), key.orgId(), key.name(), key.prefix(), key.keyHash());
    String[] scopes = key.scopes().stream().map(Permission::code).sorted().toArray(String[]::new);
    entity.issued(scopes, key.createdBy(), key.createdAt(), key.expiresAt().orElse(null));
    entityManager.persist(entity);
  }

  @Override
  public Optional<ApiKey> findByIdAndOrgId(UUID id, UUID orgId) {
    return jpa.findByIdAndOrgId(id, orgId).map(ApiKeyRepositoryAdapter::toDomain);
  }

  @Override
  public Optional<ApiKey> findByPrefixAndOrgId(String prefix, UUID orgId) {
    return jpa.findByPrefixAndOrgId(prefix, orgId).map(ApiKeyRepositoryAdapter::toDomain);
  }

  @Override
  public Page<ApiKey> findAllByOrgId(UUID orgId, Pageable pageable) {
    Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    return jpa.findAllByOrgIdOrderByCreatedAtDescIdDesc(orgId, unsorted)
        .map(ApiKeyRepositoryAdapter::toDomain);
  }

  @Override
  public Optional<UUID> findOrgIdOfUsableKey(String prefix) {
    return jpa.findOrgIdOfUsableKey(prefix);
  }

  @Override
  public void recordUse(UUID id, UUID orgId, Instant usedAt) {
    jpa.recordUse(id, orgId, usedAt);
  }

  @Override
  public void markRevoked(UUID id, UUID orgId, Instant revokedAt) {
    jpa.markRevoked(id, orgId, revokedAt);
  }

  /** Unknown codes (a permission renamed since) are dropped: a key never gains by a rename. */
  private static ApiKey toDomain(ApiKeyEntity entity) {
    Set<Permission> scopes =
        Arrays.stream(entity.getScopes())
            .map(Permission::fromCode)
            .flatMap(Optional::stream)
            .collect(Collectors.toUnmodifiableSet());
    return new ApiKey(
        entity.getId(),
        entity.getOrgId(),
        entity.getName(),
        entity.getPrefix(),
        entity.getKeyHash(),
        scopes,
        entity.getCreatedBy(),
        entity.getCreatedAt(),
        Optional.ofNullable(entity.getLastUsedAt()),
        Optional.ofNullable(entity.getExpiresAt()),
        Optional.ofNullable(entity.getRevokedAt()));
  }
}
