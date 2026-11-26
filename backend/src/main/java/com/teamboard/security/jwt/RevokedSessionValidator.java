package com.teamboard.security.jwt;

import com.teamboard.auth.application.RevokedSessions;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Rejects access tokens whose session has ended (logout, revoked on the sessions page, password
 * reset, refresh-token reuse). Also enforces that {@code sid} is present and well-formed.
 *
 * <p>Fails closed: if Redis cannot be reached, the token is rejected rather than trusted.
 */
public class RevokedSessionValidator implements OAuth2TokenValidator<Jwt> {

  private static final Logger LOG = LoggerFactory.getLogger(RevokedSessionValidator.class);
  private static final OAuth2Error INVALID =
      new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The session is not valid", null);

  private final RevokedSessions revokedSessions;

  public RevokedSessionValidator(RevokedSessions revokedSessions) {
    this.revokedSessions = revokedSessions;
  }

  @Override
  public OAuth2TokenValidatorResult validate(Jwt token) {
    return isLiveSession(token.getClaimAsString(AccessTokenClaims.SESSION_ID))
        ? OAuth2TokenValidatorResult.success()
        : OAuth2TokenValidatorResult.failure(INVALID);
  }

  private boolean isLiveSession(String sessionId) {
    Optional<UUID> id = parse(sessionId);
    return id.isPresent() && isNotRevoked(id.get());
  }

  private boolean isNotRevoked(UUID sessionId) {
    try {
      return !revokedSessions.isRevoked(sessionId);
    } catch (DataAccessException storeUnavailable) {
      LOG.error("Session revocation list unavailable; rejecting access token", storeUnavailable);
      return false;
    }
  }

  private static Optional<UUID> parse(String sessionId) {
    if (sessionId == null) {
      return Optional.empty();
    }
    try {
      return Optional.of(UUID.fromString(sessionId));
    } catch (IllegalArgumentException malformedSessionId) {
      return Optional.empty();
    }
  }
}
