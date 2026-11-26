package com.teamboard.membership.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ActorTest {

  private final UUID orgId = UUID.randomUUID();
  private final UUID userId = UUID.randomUUID();

  @Test
  void shouldHoldEverythingItsRoleGrants_whenSignedIn() {
    Actor admin = new Actor(orgId, userId, Role.ADMIN);

    assertThat(admin.permissions()).isEqualTo(RolePermissions.of(Role.ADMIN));
    assertThat(admin.has(Permission.MEMBER_REMOVE)).isTrue();
    assertThat(admin.has(Permission.ORG_DELETE)).isFalse();
  }

  @Test
  void shouldIntersectAKeysScopes_withItsCreatorsRole() {
    Actor key =
        Actor.forApiKey(
            orgId, userId, Role.MEMBER, Set.of(Permission.TASK_READ, Permission.TASK_DELETE));

    assertThat(key.permissions()).containsExactly(Permission.TASK_READ);
    assertThat(key.has(Permission.TASK_DELETE)).isFalse();
    assertThat(key.has(Permission.PROJECT_READ)).isFalse();
    assertThat(key.is(userId)).isTrue();
  }
}
