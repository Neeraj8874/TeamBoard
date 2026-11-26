package com.teamboard.security.authentication;

import com.teamboard.security.jwt.AccessTokenClaims;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the RFC 8693 {@code act} claim of an impersonation token. */
public final class ImpersonationClaims {

  private ImpersonationClaims() {}

  /** Whether the token carries an {@code act} claim at all (well-formed or not). */
  public static boolean isPresent(Jwt token) {
    return token.hasClaim(AccessTokenClaims.ACTOR);
  }

  /** {@code act.sub}: the impersonating super-admin. Empty if absent or malformed. */
  public static Optional<UUID> impersonatorId(Jwt token) {
    return member(token, "sub");
  }

  /** {@code act.sid}: the super-admin's own session. Empty if absent or malformed. */
  public static Optional<UUID> impersonatorSessionId(Jwt token) {
    return member(token, AccessTokenClaims.SESSION_ID);
  }

  private static Optional<UUID> member(Jwt token, String name) {
    if (!(token.getClaims().get(AccessTokenClaims.ACTOR) instanceof Map<?, ?> actor)
        || !(actor.get(name) instanceof String value)) {
      return Optional.empty();
    }
    try {
      return Optional.of(UUID.fromString(value));
    } catch (IllegalArgumentException malformed) {
      return Optional.empty();
    }
  }
}
