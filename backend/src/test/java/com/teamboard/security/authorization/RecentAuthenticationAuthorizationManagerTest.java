package com.teamboard.security.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teamboard.auth.application.RecentAuthentication;
import com.teamboard.auth.domain.ReauthenticationRequiredException;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authentication.AuthenticatedUserToken;
import java.time.Instant;
import java.util.UUID;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;

class RecentAuthenticationAuthorizationManagerTest {

  private final RecentAuthentication recent = mock(RecentAuthentication.class);
  private final RecentAuthenticationAuthorizationManager manager =
      new RecentAuthenticationAuthorizationManager(() -> recent);
  private final MethodInvocation invocation = mock(MethodInvocation.class);
  private final UUID session = UUID.randomUUID();

  @Test
  void shouldGrant_whenTheSessionReauthenticatedRecently() {
    when(recent.isRecent(session)).thenReturn(true);

    assertThat(manager.check(this::user, invocation).isGranted()).isTrue();
  }

  @Test
  void shouldAskForThePassword_otherwise() {
    when(recent.isRecent(session)).thenReturn(false);

    assertThatThrownBy(() -> manager.authorize(this::user, invocation))
        .isInstanceOf(ReauthenticationRequiredException.class);
  }

  @Test
  void shouldDeny_whenTheCallerIsNotASignedInUser() {
    Authentication anonymous =
        new AnonymousAuthenticationToken(
            "k", "anon", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

    assertThat(manager.authorize(() -> anonymous, invocation).isGranted()).isFalse();
  }

  private Authentication user() {
    UUID userId = UUID.randomUUID();
    Jwt jwt =
        Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .subject(userId.toString())
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();
    return new AuthenticatedUserToken(new AuthenticatedUser(userId, session), jwt);
  }
}
