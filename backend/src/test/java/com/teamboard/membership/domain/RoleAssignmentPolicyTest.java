package com.teamboard.membership.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RoleAssignmentPolicyTest {

  private static final UUID ORG = UUID.randomUUID();
  private static final UUID TARGET = UUID.randomUUID();

  @Test
  void shouldLetTheOwnerAssignEveryRoleButOwner() {
    assertThat(assignable(Role.OWNER))
        .containsExactlyInAnyOrder(Role.ADMIN, Role.MEMBER, Role.VIEWER);
  }

  @Test
  void shouldLetAnAdminAssignOnlyMemberAndViewer() {
    assertThat(assignable(Role.ADMIN)).containsExactlyInAnyOrder(Role.MEMBER, Role.VIEWER);
  }

  @ParameterizedTest
  @EnumSource(
      value = Role.class,
      names = {"MEMBER", "VIEWER"})
  void shouldLetMembersAndViewersAssignNothing(Role role) {
    assertThat(assignable(role)).isEmpty();
  }

  @Test
  void shouldLetAnAdminManageMembersAndViewersOnly() {
    assertThat(RoleAssignmentPolicy.mayManage(Role.ADMIN, Role.MEMBER)).isTrue();
    assertThat(RoleAssignmentPolicy.mayManage(Role.ADMIN, Role.VIEWER)).isTrue();
    assertThat(RoleAssignmentPolicy.mayManage(Role.ADMIN, Role.ADMIN)).isFalse();
    assertThat(RoleAssignmentPolicy.mayManage(Role.ADMIN, Role.OWNER)).isFalse();
    assertThat(RoleAssignmentPolicy.mayManage(Role.OWNER, Role.ADMIN)).isTrue();
  }

  @ParameterizedTest
  @EnumSource(Role.class)
  void shouldNeverAllowChangingOrRemovingOneself(Role role) {
    Actor self = new Actor(ORG, TARGET, role);

    assertThat(reason(RoleAssignmentPolicy.checkRoleChange(self, TARGET, role, Role.VIEWER)))
        .contains(MembershipChangeForbiddenException.Reason.OWN_MEMBERSHIP);
    assertThat(reason(RoleAssignmentPolicy.checkRemoval(self, TARGET, role)))
        .contains(MembershipChangeForbiddenException.Reason.OWN_MEMBERSHIP);
  }

  @Test
  void shouldProtectTheOwner_whoChangesOnlyByTransfer() {
    Actor owner = actor(Role.OWNER);

    assertThat(reason(RoleAssignmentPolicy.checkRoleChange(owner, TARGET, Role.MEMBER, Role.OWNER)))
        .contains(MembershipChangeForbiddenException.Reason.OWNER_REQUIRES_TRANSFER);
    assertThat(reason(RoleAssignmentPolicy.checkRemoval(actor(Role.ADMIN), TARGET, Role.OWNER)))
        .contains(MembershipChangeForbiddenException.Reason.OWNER_REQUIRES_TRANSFER);
    assertThat(reason(RoleAssignmentPolicy.checkAssign(Role.OWNER, Role.OWNER)))
        .contains(MembershipChangeForbiddenException.Reason.OWNER_REQUIRES_TRANSFER);
  }

  @Test
  void shouldExplainWhyAnAdminIsRefused() {
    Actor admin = actor(Role.ADMIN);

    assertThat(reason(RoleAssignmentPolicy.checkRoleChange(admin, TARGET, Role.MEMBER, Role.ADMIN)))
        .contains(MembershipChangeForbiddenException.Reason.ROLE_NOT_ASSIGNABLE);
    assertThat(reason(RoleAssignmentPolicy.checkRoleChange(admin, TARGET, Role.ADMIN, Role.VIEWER)))
        .contains(MembershipChangeForbiddenException.Reason.MEMBER_NOT_MANAGEABLE);
    assertThat(RoleAssignmentPolicy.checkRoleChange(admin, TARGET, Role.MEMBER, Role.VIEWER))
        .isEmpty();
    assertThat(RoleAssignmentPolicy.checkRemoval(admin, TARGET, Role.VIEWER)).isEmpty();
  }

  @Test
  void shouldUseADistinctProblemTypePerReason() {
    assertThat(
            EnumSet.allOf(MembershipChangeForbiddenException.Reason.class).stream()
                .map(r -> new MembershipChangeForbiddenException(r).code())
                .distinct())
        .hasSize(MembershipChangeForbiddenException.Reason.values().length);
  }

  private static Set<Role> assignable(Role actorRole) {
    Set<Role> roles = EnumSet.noneOf(Role.class);
    for (Role role : Role.values()) {
      if (RoleAssignmentPolicy.mayAssign(actorRole, role)) {
        roles.add(role);
      }
    }
    return roles;
  }

  private static Actor actor(Role role) {
    return new Actor(ORG, UUID.randomUUID(), role);
  }

  private static Optional<MembershipChangeForbiddenException.Reason> reason(
      Optional<MembershipChangeForbiddenException> refusal) {
    return refusal.map(MembershipChangeForbiddenException::reason);
  }
}
