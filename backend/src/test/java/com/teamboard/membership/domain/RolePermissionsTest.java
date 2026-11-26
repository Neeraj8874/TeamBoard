package com.teamboard.membership.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Pins the role × permission matrix: any change to it must change this test and the docs. */
class RolePermissionsTest {

  @Test
  void shouldGrantOwnerEverything() {
    assertThat(RolePermissions.of(Role.OWNER)).containsExactlyInAnyOrder(Permission.values());
  }

  @Test
  void shouldGrantAdminEverythingExceptDeletingOrTransferringTheOrg() {
    Set<Permission> expected = EnumSet.allOf(Permission.class);
    expected.remove(Permission.ORG_DELETE);
    expected.remove(Permission.ORG_TRANSFER_OWNERSHIP);

    assertThat(RolePermissions.of(Role.ADMIN)).containsExactlyInAnyOrderElementsOf(expected);
  }

  @Test
  void shouldLetMembersReadAndManageOnlyTheirOwnTasksAndComments() {
    assertThat(RolePermissions.of(Role.MEMBER))
        .containsExactlyInAnyOrder(
            Permission.ORG_READ,
            Permission.MEMBER_READ,
            Permission.PROJECT_READ,
            Permission.TASK_READ,
            Permission.TASK_CREATE,
            Permission.TASK_UPDATE_OWN,
            Permission.TASK_DELETE_OWN,
            Permission.COMMENT_CREATE,
            Permission.COMMENT_DELETE_OWN);
  }

  @Test
  void shouldLetViewersOnlyRead() {
    assertThat(RolePermissions.of(Role.VIEWER))
        .containsExactlyInAnyOrder(
            Permission.ORG_READ,
            Permission.MEMBER_READ,
            Permission.PROJECT_READ,
            Permission.TASK_READ);
  }

  @Test
  void shouldMakeEachRoleASubsetOfTheOneAbove() {
    assertThat(RolePermissions.of(Role.OWNER)).containsAll(RolePermissions.of(Role.ADMIN));
    assertThat(RolePermissions.of(Role.ADMIN)).containsAll(RolePermissions.of(Role.MEMBER));
    assertThat(RolePermissions.of(Role.MEMBER)).containsAll(RolePermissions.of(Role.VIEWER));
  }

  @Test
  void shouldExposeStableCodes() {
    assertThat(Permission.TASK_UPDATE.code()).isEqualTo("task:update");
    assertThat(Permission.fromCode("comment:delete-any")).contains(Permission.COMMENT_DELETE_ANY);
    assertThat(Permission.fromCode("task:fly")).isEmpty();
  }
}
