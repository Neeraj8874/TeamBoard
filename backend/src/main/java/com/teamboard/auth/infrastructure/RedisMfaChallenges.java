package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.mfa.MfaChallenge;
import com.teamboard.auth.application.mfa.MfaChallenges;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** {@link MfaChallenges} in Redis: {@code tb:mfa-pending:<sha256>} with the challenge TTL. */
@Component
class RedisMfaChallenges implements MfaChallenges {

  static final String PREFIX = "tb:mfa-pending:";

  private final RedisOneTimeSecrets secrets;

  RedisMfaChallenges(RedisOneTimeSecrets secrets) {
    this.secrets = secrets;
  }

  @Override
  public String issue(MfaChallenge challenge, Duration ttl) {
    return secrets.issue(
        PREFIX, new Stored(challenge.userId(), StoredPendingLink.orNull(challenge.link())), ttl);
  }

  @Override
  public Optional<MfaChallenge> find(String rawToken) {
    return secrets
        .find(PREFIX, rawToken, Stored.class)
        .map(stored ->
            new MfaChallenge(
                stored.userId(),
                Optional.ofNullable(stored.link()).map(StoredPendingLink::toDomain)));
  }

  @Override
  public boolean consume(String rawToken) {
    return secrets.delete(PREFIX, rawToken);
  }

  /** JSON shape; {@code link} is null when there is none. */
  record Stored(UUID userId, StoredPendingLink link) {}
}
