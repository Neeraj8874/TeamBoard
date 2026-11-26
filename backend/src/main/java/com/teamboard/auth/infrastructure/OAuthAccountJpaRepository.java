package com.teamboard.auth.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code oauth_accounts}; only {@link OAuthAccountRepositoryAdapter}. */
interface OAuthAccountJpaRepository extends Repository<OAuthAccountEntity, UUID> {

  OAuthAccountEntity saveAndFlush(OAuthAccountEntity entity);

  Optional<OAuthAccountEntity> findByProviderAndProviderUserId(
      String provider, String providerUserId);

  List<OAuthAccountEntity> findByUserIdOrderByProvider(UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from OAuthAccountEntity a where a.userId = :userId and a.provider = :provider")
  int deleteByUserAndProvider(UUID userId, String provider);
}
