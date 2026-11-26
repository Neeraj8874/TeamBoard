package com.teamboard.security.jwt;

import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authentication.AuthenticatedUserToken;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Turns a validated access token into the request's {@link AuthenticatedUser}.
 *
 * <p>Grants no authorities: the token says <em>who</em> is calling, never what they may do. Org
 * roles are resolved from the database per request (Phase 2; see ADR-0008).
 */
public class AccessTokenAuthenticationConverter
    implements Converter<Jwt, AbstractAuthenticationToken> {

  @Override
  public AbstractAuthenticationToken convert(Jwt jwt) {
    String subject = jwt.getSubject();
    String sessionId = jwt.getClaimAsString(AccessTokenClaims.SESSION_ID);
    if (subject == null || sessionId == null) {
      throw new BadCredentialsException("Access token lacks a subject or session");
    }
    try {
      AuthenticatedUser user =
          new AuthenticatedUser(UUID.fromString(subject), UUID.fromString(sessionId));
      return new AuthenticatedUserToken(user, jwt);
    } catch (IllegalArgumentException malformed) {
      throw new BadCredentialsException("Access token subject or session is malformed", malformed);
    }
  }
}
