package com.teamboard.security.jwt;

import com.teamboard.auth.application.RevokedSessions;
import com.teamboard.security.authentication.ImpersonationClaims;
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
 * For impersonation tokens: the {@code act} claim must name the super-admin and their session, and
 * that session must still be live. Signing out (or having the session revoked) therefore ends every
 * impersonation started from it. Tokens without {@code act} pass. Fails closed like {@link
 * RevokedSessionValidator}.
 */
public class ImpersonatorSessionValidator implements OAuth2TokenValidator<Jwt> {

  private static final Logger LOG = LoggerFactory.getLogger(ImpersonatorSessionValidator.class);
  private static final OAuth2Error INVALID =
      new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The impersonation is not valid", null);

  private final RevokedSessions revokedSessions;

  public ImpersonatorSessionValidator(RevokedSessions revokedSessions) {
    this.revokedSessions = revokedSessions;
  }

  @Override
  public OAuth2TokenValidatorResult validate(Jwt token) {
    if (!ImpersonationClaims.isPresent(token)) {
      return OAuth2TokenValidatorResult.success();
    }
    Optional<UUID> impersonator = ImpersonationClaims.impersonatorId(token);
    Optional<UUID> session = ImpersonationClaims.impersonatorSessionId(token);
    boolean valid =
        impersonator.isPresent()
            && session.isPresent()
            && !impersonator.get().toString().equals(token.getSubject())
            && isNotRevoked(session.get());
    return valid
        ? OAuth2TokenValidatorResult.success()
        : OAuth2TokenValidatorResult.failure(INVALID);
  }

  private boolean isNotRevoked(UUID sessionId) {
    try {
      return !revokedSessions.isRevoked(sessionId);
    } catch (DataAccessException storeUnavailable) {
      LOG.error("Session revocation list unavailable; rejecting impersonation", storeUnavailable);
      return false;
    }
  }
}
