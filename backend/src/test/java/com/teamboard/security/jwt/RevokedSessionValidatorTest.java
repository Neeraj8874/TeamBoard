package com.teamboard.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teamboard.auth.application.RevokedSessions;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.security.oauth2.jwt.Jwt;

class RevokedSessionValidatorTest {

  private final RevokedSessions revokedSessions = mock(RevokedSessions.class);
  private final RevokedSessionValidator validator = new RevokedSessionValidator(revokedSessions);
  private final UUID sessionId = UUID.randomUUID();

  @Test
  void shouldAccept_whenSessionIsLive() {
    assertThat(validator.validate(token(sessionId.toString())).hasErrors()).isFalse();
  }

  @Test
  void shouldReject_whenSessionWasRevoked() {
    when(revokedSessions.isRevoked(sessionId)).thenReturn(true);

    assertThat(validator.validate(token(sessionId.toString())).hasErrors()).isTrue();
  }

  @Test
  void shouldReject_whenSidIsMissingOrMalformed() {
    assertThat(validator.validate(token(null)).hasErrors()).isTrue();
    assertThat(validator.validate(token("not-a-uuid")).hasErrors()).isTrue();
  }

  @Test
  void shouldFailClosed_whenRedisIsUnavailable() {
    when(revokedSessions.isRevoked(sessionId)).thenThrow(new QueryTimeoutException("down"));

    assertThat(validator.validate(token(sessionId.toString())).hasErrors()).isTrue();
  }

  static Jwt token(String sid) {
    Jwt.Builder builder =
        Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .subject(UUID.randomUUID().toString())
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60));
    if (sid != null) {
      builder.claim(AccessTokenClaims.SESSION_ID, sid);
    }
    return builder.build();
  }
}
