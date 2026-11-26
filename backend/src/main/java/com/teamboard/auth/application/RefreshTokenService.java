package com.teamboard.auth.application;

import com.teamboard.auth.domain.InvalidRefreshTokenException;
import com.teamboard.auth.domain.RefreshToken;
import com.teamboard.auth.domain.SessionOrigin;
import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.common.web.ClientContext;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Starts sessions and rotates refresh tokens, with reuse detection.
 *
 * <p>Every refresh revokes the presented token and issues a successor in the same family.
 * Presenting a token that was already rotated means two parties hold the same token, and we cannot
 * tell which is legitimate, so the whole family (session) is revoked and its access tokens stop
 * working immediately. See ADR-0007.
 */
@Service
public class RefreshTokenService {

  private final RefreshTokenStore store;
  private final AccessTokenIssuer accessTokens;
  private final SecureTokenGenerator generator;
  private final IdGenerator ids;
  private final SessionRevoker revoker;
  private final SessionClock sessionClock;

  public RefreshTokenService(
      RefreshTokenStore store,
      AccessTokenIssuer accessTokens,
      SecureTokenGenerator generator,
      IdGenerator ids,
      SessionRevoker revoker,
      SessionClock sessionClock) {
    this.store = store;
    this.accessTokens = accessTokens;
    this.generator = generator;
    this.ids = ids;
    this.revoker = revoker;
    this.sessionClock = sessionClock;
  }

  /** Starts a new session (token family) for a freshly authenticated user. */
  @Transactional
  public TokenPair startSession(UUID userId, ClientContext client) {
    Instant now = sessionClock.now();
    String raw = generator.newToken();
    RefreshToken token =
        RefreshToken.startSession(
            ids.newId(),
            userId,
            TokenHashing.sha256Hex(raw),
            origin(client),
            now,
            sessionClock.refreshTokenExpiry(now, now));
    store.add(token);
    return issuePair(token, raw);
  }

  /**
   * Exchanges a refresh token for a new pair. Commits even when it throws, so a detected reuse
   * stays revoked.
   *
   * @throws InvalidRefreshTokenException if the token is unknown, expired, revoked or reused
   */
  @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
  public TokenPair rotate(String rawToken, ClientContext client) {
    RefreshToken presented =
        store
            .findByTokenHashForUpdate(TokenHashing.sha256Hex(rawToken))
            .orElseThrow(InvalidRefreshTokenException::new);
    if (presented.wasRotated()) {
      revoker.revokeCompromisedSession(presented, client);
      throw new InvalidRefreshTokenException();
    }
    Instant now = sessionClock.now();
    if (presented.isRevoked() || presented.isExpiredAt(now)) {
      throw new InvalidRefreshTokenException();
    }
    return rotateValid(presented, client, now);
  }

  private TokenPair rotateValid(RefreshToken presented, ClientContext client, Instant now) {
    String raw = generator.newToken();
    RefreshToken successor =
        presented.successor(
            ids.newId(),
            TokenHashing.sha256Hex(raw),
            origin(client),
            now,
            sessionClock.refreshTokenExpiry(presented.sessionStartedAt(), now));
    store.add(successor);
    store.update(presented.rotatedTo(successor.id(), now));
    return issuePair(successor, raw);
  }

  private TokenPair issuePair(RefreshToken token, String raw) {
    return new TokenPair(
        token.familyId(),
        accessTokens.issue(token.userId(), token.familyId()),
        new IssuedRefreshToken(raw, token.expiresAt()));
  }

  private static SessionOrigin origin(ClientContext client) {
    return new SessionOrigin(client.ipAddress(), client.userAgent());
  }
}
