package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.RefreshTokenStore;
import com.teamboard.auth.domain.RefreshToken;
import com.teamboard.auth.domain.SessionOrigin;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link RefreshTokenStore}. */
@Component
class RefreshTokenStoreAdapter implements RefreshTokenStore {

  /** Sessions are listed most recently active first, whatever sort the client asked for. */
  private static final Sort MOST_RECENT_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

  private final RefreshTokenJpaRepository jpa;
  private final EntityManager entityManager;

  RefreshTokenStoreAdapter(RefreshTokenJpaRepository jpa, EntityManager entityManager) {
    this.jpa = jpa;
    this.entityManager = entityManager;
  }

  @Override
  public void add(RefreshToken token) {
    RefreshTokenEntity entity =
        new RefreshTokenEntity(
            new RefreshTokenEntity.Snapshot(
                token.id(),
                token.userId(),
                token.familyId(),
                token.tokenHash(),
                token.origin().ipAddress(),
                token.origin().userAgent(),
                token.createdAt(),
                token.sessionStartedAt(),
                token.expiresAt()));
    entityManager.persist(entity);
  }

  @Override
  public void update(RefreshToken token) {
    jpa.findById(token.id())
        .ifPresent(entity ->
            entity.revoke(token.revokedAt().orElse(null), token.replacedBy().orElse(null)));
  }

  @Override
  public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
    return jpa.findByTokenHashForUpdate(tokenHash).map(RefreshTokenStoreAdapter::toDomain);
  }

  @Override
  public Page<RefreshToken> findActiveByUser(UUID userId, Instant now, Pageable pageable) {
    Pageable sorted =
        PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), MOST_RECENT_FIRST);
    return jpa.findActiveByUser(userId, now, sorted).map(RefreshTokenStoreAdapter::toDomain);
  }

  @Override
  public boolean isActiveSessionOf(UUID userId, UUID familyId, Instant now) {
    return jpa.existsActive(userId, familyId, now);
  }

  @Override
  public void revokeFamily(UUID familyId, Instant now) {
    jpa.revokeFamily(familyId, now);
  }

  @Override
  public List<UUID> revokeAllOfUser(UUID userId, Instant now) {
    List<UUID> families = jpa.findActiveFamilyIds(userId, now);
    jpa.revokeAllOfUser(userId, now);
    return families;
  }

  @Override
  public List<UUID> revokeAllOfUserExcept(UUID userId, UUID keptFamilyId, Instant now) {
    List<UUID> families =
        jpa.findActiveFamilyIds(userId, now).stream()
            .filter(family -> !family.equals(keptFamilyId))
            .toList();
    jpa.revokeAllOfUserExcept(userId, keptFamilyId, now);
    return families;
  }

  @Override
  public int deleteExpiredBefore(Instant cutoff) {
    return jpa.deleteExpiredBefore(cutoff);
  }

  private static RefreshToken toDomain(RefreshTokenEntity entity) {
    return new RefreshToken(
        entity.getId(),
        entity.getUserId(),
        entity.getFamilyId(),
        entity.getTokenHash(),
        new SessionOrigin(entity.getIpAddress(), entity.getUserAgent()),
        entity.getCreatedAt(),
        entity.getSessionStartedAt(),
        entity.getExpiresAt(),
        Optional.ofNullable(entity.getRevokedAt()),
        Optional.ofNullable(entity.getReplacedBy()));
  }
}
