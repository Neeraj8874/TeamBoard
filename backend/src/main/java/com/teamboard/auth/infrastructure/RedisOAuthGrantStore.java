package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.oauth.HandoffGrant;
import com.teamboard.auth.application.oauth.OAuthGrantStore;
import com.teamboard.auth.application.oauth.PendingLink;
import com.teamboard.common.crypto.TokenHashing;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * {@link OAuthGrantStore} in Redis: {@code tb:oauth-handoff:<sha256>} (60 s) and {@code
 * tb:oauth-link:<sha256>} (10 min).
 */
@Component
class RedisOAuthGrantStore implements OAuthGrantStore {

  static final String HANDOFF_PREFIX = "tb:oauth-handoff:";
  static final String LINK_PREFIX = "tb:oauth-link:";

  private final RedisOneTimeSecrets secrets;

  RedisOAuthGrantStore(RedisOneTimeSecrets secrets) {
    this.secrets = secrets;
  }

  @Override
  public String issueHandoff(HandoffGrant grant, String bindingHash, Duration ttl) {
    StoredHandoff stored =
        new StoredHandoff(
            grant.userId(), StoredPendingLink.orNull(grant.linkRequired()), bindingHash);
    return secrets.issue(HANDOFF_PREFIX, stored, ttl);
  }

  @Override
  public Optional<HandoffGrant> redeemHandoff(String code, String bindingHash) {
    return secrets
        .take(HANDOFF_PREFIX, code, StoredHandoff.class)
        .filter(stored -> TokenHashing.digestsMatch(stored.bindingHash(), bindingHash))
        .map(stored ->
            new HandoffGrant(
                stored.userId(),
                Optional.ofNullable(stored.link()).map(StoredPendingLink::toDomain)));
  }

  @Override
  public String issueLink(PendingLink link, Duration ttl) {
    return secrets.issue(LINK_PREFIX, StoredPendingLink.of(link), ttl);
  }

  @Override
  public Optional<PendingLink> findLink(String token) {
    return secrets
        .find(LINK_PREFIX, token, StoredPendingLink.class)
        .map(StoredPendingLink::toDomain);
  }

  @Override
  public boolean consumeLink(String token) {
    return secrets.delete(LINK_PREFIX, token);
  }

  /** JSON shape of a handoff grant; {@code link} is null for a plain sign-in. */
  record StoredHandoff(UUID userId, StoredPendingLink link, String bindingHash) {}
}
