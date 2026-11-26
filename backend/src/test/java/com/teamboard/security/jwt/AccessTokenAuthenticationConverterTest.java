package com.teamboard.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authentication.AuthenticatedUserToken;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;

class AccessTokenAuthenticationConverterTest {

  private final AccessTokenAuthenticationConverter converter =
      new AccessTokenAuthenticationConverter();

  @Test
  void shouldExposeUserAndSession_andGrantNoAuthorities() {
    UUID userId = UUID.randomUUID();
    UUID sessionId = UUID.randomUUID();
    Jwt jwt = jwt(userId.toString(), sessionId.toString());

    AuthenticatedUserToken authentication = (AuthenticatedUserToken) converter.convert(jwt);

    assertThat(authentication.getPrincipal()).isEqualTo(new AuthenticatedUser(userId, sessionId));
    assertThat(authentication.getAuthorities()).isEmpty();
    assertThat(authentication.isAuthenticated()).isTrue();
    assertThat(authentication.getName()).isEqualTo(userId.toString());
    assertThat(authentication.getCredentials()).isEqualTo("");
    assertThat(authentication.token()).isSameAs(jwt);
  }

  @Test
  void shouldReject_whenClaimsAreMalformed() {
    assertThatThrownBy(() -> converter.convert(jwt("nope", UUID.randomUUID().toString())))
        .isInstanceOf(BadCredentialsException.class);
    assertThatThrownBy(() -> converter.convert(jwt(UUID.randomUUID().toString(), null)))
        .isInstanceOf(BadCredentialsException.class);
  }

  @Test
  void shouldCompareTokensByPrincipal() {
    UUID userId = UUID.randomUUID();
    UUID sessionId = UUID.randomUUID();
    Jwt jwt = jwt(userId.toString(), sessionId.toString());

    assertThat(converter.convert(jwt)).isEqualTo(converter.convert(jwt));
    assertThat(converter.convert(jwt).hashCode()).isEqualTo(converter.convert(jwt).hashCode());
    assertThat(converter.convert(jwt))
        .isNotEqualTo(converter.convert(jwt(userId.toString(), UUID.randomUUID().toString())));
  }

  private static Jwt jwt(String subject, String sessionId) {
    Jwt.Builder builder =
        Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .subject(subject)
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60));
    if (sessionId != null) {
      builder.claim(AccessTokenClaims.SESSION_ID, sessionId);
    }
    return builder.build();
  }
}
