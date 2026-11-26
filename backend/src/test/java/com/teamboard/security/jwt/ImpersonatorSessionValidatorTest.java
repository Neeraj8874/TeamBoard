package com.teamboard.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teamboard.auth.application.RevokedSessions;
import com.teamboard.support.AuthenticationFixtures;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.security.oauth2.jwt.Jwt;

class ImpersonatorSessionValidatorTest {

  private final RevokedSessions revoked = mock(RevokedSessions.class);
  private final ImpersonatorSessionValidator validator = new ImpersonatorSessionValidator(revoked);
  private final UUID user = UUID.randomUUID();
  private final UUID admin = UUID.randomUUID();
  private final UUID adminSession = UUID.randomUUID();

  @Test
  void shouldIgnoreOrdinaryTokens() {
    assertThat(validator.validate(AuthenticationFixtures.jwt(user).build()).hasErrors()).isFalse();
  }

  @Test
  void shouldAcceptAWellFormedImpersonation_whileTheAdminSessionLives() {
    assertThat(
            validator
                .validate(
                    withActor(Map.of("sub", admin.toString(), "sid", adminSession.toString())))
                .hasErrors())
        .isFalse();
  }

  @Test
  void shouldReject_whenTheAdminSessionIsRevokedOrTheStoreIsDown() {
    Jwt token = withActor(Map.of("sub", admin.toString(), "sid", adminSession.toString()));
    when(revoked.isRevoked(adminSession)).thenReturn(true);
    assertThat(validator.validate(token).hasErrors()).isTrue();

    when(revoked.isRevoked(adminSession)).thenThrow(new QueryTimeoutException("down"));
    assertThat(validator.validate(token).hasErrors()).isTrue();
  }

  @Test
  void shouldRejectMalformedOrSelfReferentialActors() {
    for (Object actor :
        new Object[] {
          "not-an-object",
          Map.of("sub", admin.toString()),
          Map.of("sub", "nope", "sid", adminSession.toString()),
          Map.of("sub", user.toString(), "sid", adminSession.toString())
        }) {
      assertThat(validator.validate(withActor(actor)).hasErrors()).as(actor.toString()).isTrue();
    }
  }

  private Jwt withActor(Object actor) {
    return AuthenticationFixtures.jwt(user).claim("act", actor).build();
  }
}
