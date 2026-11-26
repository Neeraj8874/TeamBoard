package com.teamboard.auth.application;

import com.teamboard.auth.domain.InvalidVerificationTokenException;
import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.id.IdGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Issues and consumes emailed single-use tokens. Always part of a caller's transaction. */
@Component
public class VerificationTokens {

  private final VerificationTokenStore store;
  private final SecureTokenGenerator generator;
  private final IdGenerator ids;
  private final Clock clock;

  public VerificationTokens(
      VerificationTokenStore store, SecureTokenGenerator generator, IdGenerator ids, Clock clock) {
    this.store = store;
    this.generator = generator;
    this.ids = ids;
    this.clock = clock;
  }

  /**
   * Issues a new token and supersedes any outstanding one of the same type, so only the most recent
   * email link works.
   *
   * @return the raw token, to be emailed and then forgotten
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public String issue(UUID userId, VerificationTokenType type, Duration ttl) {
    Instant now = clock.instant();
    store.invalidateOutstanding(userId, type, now);
    String raw = generator.newToken();
    store.add(
        VerificationToken.issue(
            ids.newId(), userId, type, TokenHashing.sha256Hex(raw), now, now.plus(ttl)));
    return raw;
  }

  /**
   * Issues an email-change token for {@code newEmail}, superseding any earlier email-change link.
   *
   * @return the raw token, to be emailed to the new address and then forgotten
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public String issueEmailChange(UUID userId, String newEmail, Duration ttl) {
    Instant now = clock.instant();
    store.invalidateOutstanding(userId, VerificationTokenType.EMAIL_CHANGE, now);
    String raw = generator.newToken();
    store.add(
        VerificationToken.issueEmailChange(
            ids.newId(), userId, newEmail, TokenHashing.sha256Hex(raw), now, now.plus(ttl)));
    return raw;
  }

  /**
   * Consumes a token. Unknown, expired, used and wrong-type tokens all fail identically.
   *
   * @throws InvalidVerificationTokenException if the token cannot be used for {@code purpose}
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public VerificationToken consume(String rawToken, VerificationTokenType purpose) {
    Instant now = clock.instant();
    VerificationToken token =
        store
            .findByTokenHashForUpdate(TokenHashing.sha256Hex(rawToken))
            .filter(candidate -> candidate.isUsableFor(purpose, now))
            .orElseThrow(InvalidVerificationTokenException::new);
    store.update(token.markUsed(now));
    return token;
  }

  /** Supersedes every outstanding token of {@code type} for the user. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void invalidateOutstanding(UUID userId, VerificationTokenType type) {
    store.invalidateOutstanding(userId, type, clock.instant());
  }
}
