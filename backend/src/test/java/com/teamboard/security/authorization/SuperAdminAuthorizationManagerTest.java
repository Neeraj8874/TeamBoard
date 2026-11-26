package com.teamboard.security.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authentication.ApiKeyAuthenticationToken;
import com.teamboard.security.authentication.ApiKeyPrincipal;
import com.teamboard.support.AuthenticationFixtures;
import com.teamboard.user.application.UserDirectoryService;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;

class SuperAdminAuthorizationManagerTest {

  private final UserDirectoryService users = mock(UserDirectoryService.class);
  private final SuperAdminAuthorizationManager<Object> manager =
      new SuperAdminAuthorizationManager<>(() -> users);
  private final UUID admin = UUID.randomUUID();

  @Test
  void shouldGrant_aSuperAdminSignedInAsThemselves() {
    when(users.isSuperAdmin(admin)).thenReturn(true);

    assertThat(
            manager.authorize(() -> AuthenticationFixtures.user(admin), new Object()).isGranted())
        .isTrue();
    assertThat(manager.check(() -> AuthenticationFixtures.user(admin), new Object()).isGranted())
        .isTrue();
  }

  @Test
  void shouldDeny_ordinaryUsersImpersonationsApiKeysAndAnonymous() {
    UUID user = UUID.randomUUID();
    when(users.isSuperAdmin(admin)).thenReturn(true);
    Authentication anonymous =
        new AnonymousAuthenticationToken("k", "anon", AuthorityUtils.createAuthorityList("ROLE_A"));
    Authentication key =
        ApiKeyAuthenticationToken.verified(
            new ApiKeyPrincipal(
                UUID.randomUUID(), UUID.randomUUID(), admin, Set.of(Permission.ORG_READ)));

    assertThat(manager.authorize(() -> AuthenticationFixtures.user(user), this).isGranted())
        .isFalse();
    assertThat(
            manager
                .authorize(() -> AuthenticationFixtures.impersonation(admin, user), this)
                .isGranted())
        .isFalse();
    assertThat(manager.authorize(() -> key, this).isGranted()).isFalse();
    assertThat(manager.authorize(() -> anonymous, this).isGranted()).isFalse();
  }
}
