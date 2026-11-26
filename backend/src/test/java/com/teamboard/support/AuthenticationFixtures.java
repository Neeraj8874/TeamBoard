package com.teamboard.support;

import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authentication.AuthenticatedUserToken;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** Authenticated tokens for unit tests, with and without the impersonation {@code act} claim. */
public final class AuthenticationFixtures {

  private AuthenticationFixtures() {}

  public static AuthenticatedUserToken user(UUID userId) {
    return new AuthenticatedUserToken(
        new AuthenticatedUser(userId, UUID.randomUUID()), jwt(userId).build());
  }

  public static AuthenticatedUserToken impersonation(UUID userId, UUID impersonatorId) {
    Jwt token =
        jwt(userId)
            .claim(
                "act",
                Map.of("sub", impersonatorId.toString(), "sid", UUID.randomUUID().toString()))
            .build();
    return new AuthenticatedUserToken(new AuthenticatedUser(userId, UUID.randomUUID()), token);
  }

  public static Jwt.Builder jwt(UUID userId) {
    return Jwt.withTokenValue("t")
        .header("alg", "RS256")
        .subject(userId.toString())
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(60));
  }
}
