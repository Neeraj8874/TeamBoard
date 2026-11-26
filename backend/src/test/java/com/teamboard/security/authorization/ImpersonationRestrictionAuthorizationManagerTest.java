package com.teamboard.security.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teamboard.admin.domain.ImpersonationRestrictedException;
import com.teamboard.auth.application.RecentAuthentication;
import com.teamboard.support.AuthenticationFixtures;
import java.util.UUID;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.Test;

class ImpersonationRestrictionAuthorizationManagerTest {

  private final ImpersonationRestrictionAuthorizationManager manager =
      new ImpersonationRestrictionAuthorizationManager();
  private final MethodInvocation invocation = mock(MethodInvocation.class);

  @Test
  void shouldPassAnOrdinarySignIn() {
    assertThat(
            manager
                .check(() -> AuthenticationFixtures.user(UUID.randomUUID()), invocation)
                .isGranted())
        .isTrue();
  }

  @Test
  void shouldRefuseAnImpersonation_withItsOwnProblem() {
    assertThatThrownBy(() ->
            manager.authorize(
                () -> AuthenticationFixtures.impersonation(UUID.randomUUID(), UUID.randomUUID()),
                invocation))
        .isInstanceOf(ImpersonationRestrictedException.class);
  }

  @Test
  void shouldNeverOfferSudoMode_toAnImpersonator() {
    RecentAuthentication recent = mock(RecentAuthentication.class);
    when(recent.isRecent(org.mockito.ArgumentMatchers.any())).thenReturn(true);
    RecentAuthenticationAuthorizationManager sudo =
        new RecentAuthenticationAuthorizationManager(() -> recent);

    assertThatThrownBy(() ->
            sudo.authorize(
                () -> AuthenticationFixtures.impersonation(UUID.randomUUID(), UUID.randomUUID()),
                invocation))
        .isInstanceOf(ImpersonationRestrictedException.class);
  }
}
