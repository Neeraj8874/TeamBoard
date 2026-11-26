package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.oauth.OAuthAccountRepository;
import com.teamboard.auth.domain.oauth.OAuthAccount;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link OAuthAccountRepository}. */
@Component
class OAuthAccountRepositoryAdapter implements OAuthAccountRepository {

  private static final int ONE_ROW = 1;

  private final OAuthAccountJpaRepository jpa;

  OAuthAccountRepositoryAdapter(OAuthAccountJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public Optional<OAuthAccount> findByProviderSubject(String provider, String providerUserId) {
    return jpa.findByProviderAndProviderUserId(provider, providerUserId)
        .map(OAuthAccountRepositoryAdapter::toDomain);
  }

  @Override
  public List<OAuthAccount> findAllOf(UUID userId) {
    return jpa.findByUserIdOrderByProvider(userId).stream()
        .map(OAuthAccountRepositoryAdapter::toDomain)
        .toList();
  }

  @Override
  public void add(OAuthAccount account) {
    jpa.saveAndFlush(
        new OAuthAccountEntity(
            account.id(),
            account.userId(),
            account.provider(),
            account.providerUserId(),
            account.email(),
            account.linkedAt()));
  }

  @Override
  public boolean remove(UUID userId, String provider) {
    return jpa.deleteByUserAndProvider(userId, provider) == ONE_ROW;
  }

  private static OAuthAccount toDomain(OAuthAccountEntity entity) {
    return new OAuthAccount(
        entity.getId(),
        entity.getUserId(),
        entity.getProvider(),
        entity.getProviderUserId(),
        entity.getEmail(),
        entity.getLinkedAt());
  }
}
