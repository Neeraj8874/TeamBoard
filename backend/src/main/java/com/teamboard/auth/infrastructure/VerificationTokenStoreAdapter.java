package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.VerificationTokenStore;
import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link VerificationTokenStore}. */
@Component
class VerificationTokenStoreAdapter implements VerificationTokenStore {

  private final VerificationTokenJpaRepository jpa;
  private final EntityManager entityManager;

  VerificationTokenStoreAdapter(VerificationTokenJpaRepository jpa, EntityManager entityManager) {
    this.jpa = jpa;
    this.entityManager = entityManager;
  }

  @Override
  public void add(VerificationToken token) {
    entityManager.persist(new VerificationTokenEntity(token));
  }

  @Override
  public void update(VerificationToken token) {
    token.usedAt().ifPresent(usedAt -> jpa.findById(token.id()).ifPresent(e -> e.markUsed(usedAt)));
  }

  @Override
  public Optional<VerificationToken> findByTokenHashForUpdate(String tokenHash) {
    return jpa.findByTokenHashForUpdate(tokenHash).map(VerificationTokenStoreAdapter::toDomain);
  }

  @Override
  public void invalidateOutstanding(UUID userId, VerificationTokenType type, Instant now) {
    jpa.invalidateOutstanding(userId, type, now);
  }

  @Override
  public int deleteExpiredBefore(Instant cutoff) {
    return jpa.deleteExpiredBefore(cutoff);
  }

  private static VerificationToken toDomain(VerificationTokenEntity entity) {
    return new VerificationToken(
        entity.getId(),
        entity.getUserId(),
        entity.getType(),
        entity.getTokenHash(),
        entity.getCreatedAt(),
        entity.getExpiresAt(),
        Optional.ofNullable(entity.getUsedAt()),
        Optional.ofNullable(entity.getNewEmail()));
  }
}
