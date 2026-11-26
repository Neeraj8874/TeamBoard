package com.teamboard.apikey.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.membership.domain.Permission;
import com.teamboard.membership.domain.Role;
import com.teamboard.membership.domain.RolePermissions;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ApiKeyScopesTest {

  @Test
  void shouldParseKnownCodes_ignoringDuplicates() {
    assertThat(ApiKeyScopes.parse(List.of("task:read", "task:read", "comment:create")))
        .containsExactlyInAnyOrder(Permission.TASK_READ, Permission.COMMENT_CREATE);
  }

  @Test
  void shouldRefuseUnknownEmptyOrNonDelegableScopes() {
    for (List<String> scopes :
        List.of(
            List.<String>of(),
            List.of("task:read", "TASK_READ"),
            List.of("apikey:manage"),
            List.of("org:delete"),
            List.of("task:read", "org:transfer-ownership"))) {
      assertThatThrownBy(() -> ApiKeyScopes.parse(scopes))
          .as(scopes.toString())
          .isInstanceOf(InvalidApiKeyScopeException.class);
    }
  }

  @Test
  void shouldAllowOnlyPermissionsTheCreatorHolds() {
    Set<Permission> member = RolePermissions.of(Role.MEMBER);

    assertThat(ApiKeyScopes.checkHeldBy(Set.of(Permission.TASK_CREATE), member)).isEmpty();
    assertThat(ApiKeyScopes.checkHeldBy(Set.of(Permission.TASK_DELETE), member))
        .containsInstanceOf(ApiKeyScopeNotHeldException.class);
  }

  @Test
  void shouldKeepCredentialAndOrgLifecyclePermissionsOutOfEveryKey() {
    assertThat(ApiKeyScopes.NON_DELEGABLE)
        .containsExactlyInAnyOrder(
            Permission.APIKEY_MANAGE, Permission.ORG_DELETE, Permission.ORG_TRANSFER_OWNERSHIP);
  }
}
