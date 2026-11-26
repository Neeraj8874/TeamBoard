package com.teamboard.security.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teamboard.common.tenant.TenantContext;
import com.teamboard.membership.application.MembershipLookup;
import com.teamboard.membership.application.OrgNotFoundException;
import com.teamboard.membership.domain.Permission;
import com.teamboard.membership.domain.Role;
import com.teamboard.security.authentication.ApiKeyAuthenticationToken;
import com.teamboard.security.authentication.ApiKeyPrincipal;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authentication.AuthenticatedUserToken;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;

class PermissionAuthorizationManagerTest {

  private final MembershipLookup memberships = mock(MembershipLookup.class);
  private final PermissionAuthorizationManager manager =
      new PermissionAuthorizationManager(() -> memberships);
  private final CurrentActor currentActor = new CurrentActor();
  private final UUID orgId = UUID.randomUUID();
  private final UUID userId = UUID.randomUUID();

  @AfterEach
  void clear() {
    TenantContext.clear();
    CurrentActor.clear();
  }

  @Test
  void shouldGrantAndBindTenantAndActor_whenRoleHasThePermission() throws Exception {
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.of(Role.ADMIN));

    boolean granted = manager.authorize(this::user, invocation("updateProject", orgId)).isGranted();

    assertThat(granted).isTrue();
    assertThat(TenantContext.currentOrgId()).contains(orgId);
    assertThat(currentActor.require().role()).isEqualTo(Role.ADMIN);
  }

  @Test
  void shouldDenyWithoutBindingAnything_whenRoleLacksThePermission() throws Exception {
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.of(Role.VIEWER));

    boolean granted = manager.check(this::user, invocation("updateProject", orgId)).isGranted();

    assertThat(granted).isFalse();
    assertThat(TenantContext.currentOrgId()).isEmpty();
    assertThatThrownBy(currentActor::require).isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void shouldAcceptAnyOfSeveralPermissions() throws Exception {
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.of(Role.MEMBER));

    assertThat(manager.authorize(this::user, invocation("updateTask", orgId)).isGranted()).isTrue();
  }

  @Test
  void shouldAnswerNotFound_whenCallerIsNotAMember() throws Exception {
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> manager.authorize(this::user, invocation("updateProject", orgId)))
        .isInstanceOf(OrgNotFoundException.class);
  }

  @Test
  void shouldDeny_whenNotAuthenticatedWithAnAccessToken() throws Exception {
    Authentication anonymous =
        new AnonymousAuthenticationToken(
            "k", "anon", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

    assertThat(manager.authorize(() -> anonymous, invocation("updateProject", orgId)).isGranted())
        .isFalse();
  }

  @Test
  void shouldFailClosed_whenTheMethodHasNoOrgId() throws Exception {
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.of(Role.OWNER));

    assertThatThrownBy(() -> manager.authorize(this::user, invocation("noOrg", "x")))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void shouldGrantAnApiKeyOnlyItsScopes_actingAsItsCreator() throws Exception {
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.of(Role.OWNER));
    Authentication key = apiKey(orgId, Set.of(Permission.PROJECT_UPDATE));

    assertThat(manager.authorize(() -> key, invocation("updateProject", orgId)).isGranted())
        .isTrue();
    assertThat(currentActor.require().userId()).isEqualTo(userId);
    assertThat(currentActor.require().permissions()).containsExactly(Permission.PROJECT_UPDATE);
    CurrentActor.clear();
    assertThat(manager.authorize(() -> key, invocation("updateTask", orgId)).isGranted()).isFalse();
  }

  @Test
  void shouldNarrowAnApiKey_toItsCreatorsCurrentRole() throws Exception {
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.of(Role.VIEWER));
    Authentication key = apiKey(orgId, Set.of(Permission.PROJECT_UPDATE));

    assertThat(manager.authorize(() -> key, invocation("updateProject", orgId)).isGranted())
        .isFalse();
  }

  @Test
  void shouldAnswerNotFound_forAKeyOfAnotherOrgOrWhoseCreatorLeft() throws Exception {
    Authentication foreignKey = apiKey(UUID.randomUUID(), Set.of(Permission.PROJECT_UPDATE));
    Authentication orphanKey = apiKey(orgId, Set.of(Permission.PROJECT_UPDATE));
    when(memberships.roleOf(orgId, userId)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () -> manager.authorize(() -> foreignKey, invocation("updateProject", orgId)))
        .isInstanceOf(OrgNotFoundException.class);
    assertThatThrownBy(() -> manager.authorize(() -> orphanKey, invocation("updateProject", orgId)))
        .isInstanceOf(OrgNotFoundException.class);
  }

  private Authentication apiKey(UUID keyOrg, Set<Permission> scopes) {
    return ApiKeyAuthenticationToken.verified(
        new ApiKeyPrincipal(UUID.randomUUID(), keyOrg, userId, scopes));
  }

  private Authentication user() {
    Jwt jwt =
        Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .subject(userId.toString())
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();
    return new AuthenticatedUserToken(new AuthenticatedUser(userId, UUID.randomUUID()), jwt);
  }

  private static MethodInvocation invocation(String name, Object argument) throws Exception {
    Method method = Endpoints.class.getDeclaredMethod(name, argument.getClass());
    MethodInvocation invocation = mock(MethodInvocation.class);
    when(invocation.getMethod()).thenReturn(method);
    when(invocation.getArguments()).thenReturn(new Object[] {argument});
    return invocation;
  }

  @SuppressWarnings("unused") // Reflection targets only.
  static class Endpoints {

    @RequirePermission(Permission.PROJECT_UPDATE)
    void updateProject(UUID orgId) {
      // Never invoked.
    }

    @RequirePermission({Permission.TASK_UPDATE, Permission.TASK_UPDATE_OWN})
    void updateTask(UUID orgId) {
      // Never invoked.
    }

    @RequirePermission(Permission.ORG_READ)
    void noOrg(String other) {
      // Never invoked.
    }
  }
}
