package com.teamboard.membership.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Role changes and removal: the role-management rules, end to end. */
class MemberManagementIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private AuthTestClient auth;
  private OrgTestClient orgs;
  private UUID orgId;
  private Account owner;
  private Account admin;
  private Account member;

  /** A signed-in user: id and access token. */
  private record Account(UUID id, String token) {}

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    owner = signIn();
    orgId = orgs.createOrg(owner.token(), "Managed Org");
    admin = join("ADMIN");
    member = join("MEMBER");
  }

  @Test
  void shouldApplyARoleChangeImmediately() throws Exception {
    permissionsOf(member).andExpect(jsonPath("$.role").value("MEMBER"));

    changeRole(owner, member, "ADMIN")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userId").value(member.id().toString()))
        .andExpect(jsonPath("$.role").value("ADMIN"));

    // The cached MEMBER role was evicted: the very next request sees ADMIN.
    permissionsOf(member).andExpect(jsonPath("$.role").value("ADMIN"));
    orgs.call(
            member.token(),
            HttpMethod.POST,
            "/api/orgs/" + orgId + "/projects",
            Map.of("name", "Now allowed", "description", "", "archived", false))
        .andExpect(status().isCreated());
  }

  @Test
  void shouldLetAnAdminManageOnlyMembersAndViewers() throws Exception {
    Account otherAdmin = join("ADMIN");

    changeRole(admin, member, "VIEWER").andExpect(status().isOk());
    changeRole(admin, member, "ADMIN")
        .andExpect(status().isForbidden())
        .andExpect(problemType("role-not-assignable"));
    changeRole(admin, otherAdmin, "MEMBER")
        .andExpect(status().isForbidden())
        .andExpect(problemType("member-not-manageable"));
    remove(admin, otherAdmin)
        .andExpect(status().isForbidden())
        .andExpect(problemType("member-not-manageable"));
  }

  @Test
  void shouldLetTheOwnerGrantAndRevokeAdmin() throws Exception {
    changeRole(owner, member, "ADMIN").andExpect(status().isOk());
    changeRole(owner, admin, "VIEWER").andExpect(status().isOk());
    remove(owner, member).andExpect(status().isNoContent());
  }

  @Test
  void shouldNeverLetAnyoneChangeOrRemoveThemselves() throws Exception {
    changeRole(owner, owner, "ADMIN")
        .andExpect(status().isForbidden())
        .andExpect(problemType("cannot-change-own-membership"));
    changeRole(admin, admin, "VIEWER").andExpect(problemType("cannot-change-own-membership"));
    remove(admin, admin).andExpect(problemType("cannot-change-own-membership"));
  }

  @Test
  void shouldKeepExactlyOneOwner_changedOnlyByTransfer() throws Exception {
    changeRole(owner, member, "OWNER")
        .andExpect(status().isForbidden())
        .andExpect(problemType("owner-requires-transfer"));
    changeRole(admin, owner, "MEMBER").andExpect(problemType("owner-requires-transfer"));
    remove(admin, owner).andExpect(problemType("owner-requires-transfer"));

    assertThat(ownerCount()).isEqualTo(1);
  }

  @Test
  void shouldReturn404_forUsersWhoAreNotMembersHere() throws Exception {
    Account outsider = signIn();
    orgs.createOrg(outsider.token(), "Outsider Org");

    changeRole(owner, outsider, "VIEWER")
        .andExpect(status().isNotFound())
        .andExpect(problemType("member-not-found"));
    remove(owner, new Account(UUID.randomUUID(), null))
        .andExpect(status().isNotFound())
        .andExpect(problemType("member-not-found"));
  }

  @Test
  void shouldEndAccessAndUnassignTasks_whenAMemberIsRemoved() throws Exception {
    UUID project = orgs.createProject(owner.token(), orgId);
    UUID ownTask = orgs.createTask(member.token(), orgId, project);
    orgs.call(
            owner.token(),
            HttpMethod.PUT,
            "/api/orgs/" + orgId + "/tasks/" + ownTask,
            Map.of(
                "title",
                "T",
                "description",
                "",
                "status",
                "TODO",
                "assigneeId",
                member.id().toString(),
                "version",
                0))
        .andExpect(status().isOk());
    permissionsOf(member).andExpect(status().isOk());

    remove(admin, member).andExpect(status().isNoContent());

    permissionsOf(member).andExpect(status().isNotFound()).andExpect(problemType("org-not-found"));
    orgs.call(owner.token(), HttpMethod.GET, "/api/orgs/" + orgId + "/tasks/" + ownTask, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.assigneeId").doesNotExist())
        .andExpect(jsonPath("$.createdBy").value(member.id().toString()));
  }

  @Test
  void shouldRejectAnUnknownRole_andMassAssignment() throws Exception {
    orgs.call(owner.token(), HttpMethod.PATCH, memberPath(member), Map.of("role", "GOD"))
        .andExpect(status().isBadRequest());
    orgs.call(
            owner.token(),
            HttpMethod.PATCH,
            memberPath(member),
            Map.of("role", "VIEWER", "orgId", UUID.randomUUID().toString()))
        .andExpect(status().isBadRequest());
  }

  private Account signIn() throws Exception {
    AuthTestClient.TestUser user = auth.registerVerifiedUser();
    return new Account(orgs.userIdOf(user.email()), auth.loginOk(user).accessToken());
  }

  private Account join(String role) throws Exception {
    Account account = signIn();
    orgs.addMember(orgId, account.id(), role);
    return account;
  }

  private ResultActions changeRole(Account actor, Account target, String role) throws Exception {
    return orgs.call(actor.token(), HttpMethod.PATCH, memberPath(target), Map.of("role", role));
  }

  private ResultActions remove(Account actor, Account target) throws Exception {
    return orgs.call(actor.token(), HttpMethod.DELETE, memberPath(target), null);
  }

  private ResultActions permissionsOf(Account account) throws Exception {
    return orgs.call(
        account.token(), HttpMethod.GET, "/api/orgs/" + orgId + "/me/permissions", null);
  }

  private String memberPath(Account target) {
    return "/api/orgs/" + orgId + "/members/" + target.id();
  }

  private int ownerCount() {
    return orgs.ownerJdbc()
        .queryForObject(
            "select count(*) from memberships where org_id = ? and role = 'OWNER'",
            Integer.class,
            orgId);
  }
}
