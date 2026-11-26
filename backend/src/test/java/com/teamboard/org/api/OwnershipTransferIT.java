package com.teamboard.org.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Ownership transfer: owner only, sudo mode required, atomic role swap. */
class OwnershipTransferIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private StringRedisTemplate redis;
  private AuthTestClient auth;
  private OrgTestClient orgs;
  private UUID orgId;
  private Account owner;
  private Account admin;

  /** A signed-in user: id, credentials and access token. */
  private record Account(UUID id, AuthTestClient.TestUser user, String token) {}

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    owner = signIn();
    orgId = orgs.createOrg(owner.token(), "Transferable Org");
    admin = join("ADMIN");
  }

  @Test
  void shouldSwapRoles_andRecordTheNewOwner() throws Exception {
    Account viewer = join("VIEWER");

    transfer(owner, viewer.id())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ownerId").value(viewer.id().toString()));

    roleOf(viewer).andExpect(jsonPath("$.role").value("OWNER"));
    roleOf(owner).andExpect(jsonPath("$.role").value("ADMIN"));
    assertThat(owners()).containsExactly(viewer.id());
    transfer(owner, admin.id()).andExpect(status().isForbidden());
  }

  @Test
  void shouldRequireARecentPasswordCheck() throws Exception {
    forgetRecentAuthentication(owner);

    transfer(owner, admin.id())
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
    reauthenticate(owner, "wrong-password-123")
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-failed"));
    transfer(owner, admin.id()).andExpect(problemType("reauthentication-required"));

    reauthenticate(owner, owner.user().password()).andExpect(status().isNoContent());

    transfer(owner, admin.id()).andExpect(status().isOk());
  }

  @Test
  void shouldScopeSudoModeToOneSession() throws Exception {
    String secondSession = auth.loginOk(owner.user()).accessToken();
    Account onSecondDevice = new Account(owner.id(), owner.user(), secondSession);
    forgetRecentAuthentication(owner);
    forgetRecentAuthentication(onSecondDevice);

    reauthenticate(owner, owner.user().password()).andExpect(status().isNoContent());

    transfer(onSecondDevice, admin.id()).andExpect(problemType("reauthentication-required"));
  }

  @Test
  void shouldDecidePermissionBeforeAskingForAPassword() throws Exception {
    Account member = join("MEMBER");
    Account outsider = signIn();
    orgs.createOrg(outsider.token(), "Outsider Org");

    transfer(admin, member.id())
        .andExpect(status().isForbidden())
        .andExpect(problemType("access-denied"));
    transfer(member, admin.id()).andExpect(problemType("access-denied"));
    transfer(outsider, admin.id())
        .andExpect(status().isNotFound())
        .andExpect(problemType("org-not-found"));
    auth.postJson("/api/orgs/" + orgId + "/ownership-transfer", Map.of("newOwnerId", admin.id()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldOnlyTransferToAnotherMember() throws Exception {
    Account outsider = signIn();

    transfer(owner, outsider.id())
        .andExpect(status().isNotFound())
        .andExpect(problemType("member-not-found"));
    transfer(owner, owner.id())
        .andExpect(status().isForbidden())
        .andExpect(problemType("ownership-transfer-to-self"));
    assertThat(owners()).containsExactly(owner.id());
  }

  @Test
  void shouldLetOnlyOneOfTwoConcurrentTransfersSucceed() throws Exception {
    Account viewer = join("VIEWER");
    List<Callable<Integer>> transfers = new ArrayList<>();
    for (UUID target : List.of(admin.id(), viewer.id())) {
      transfers.add(() -> transfer(owner, target).andReturn().getResponse().getStatus());
    }

    List<Integer> statuses = new ArrayList<>();
    try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
      for (Future<Integer> result : pool.invokeAll(transfers)) {
        statuses.add(result.get());
      }
    }

    assertThat(statuses).containsExactlyInAnyOrder(200, 403);
    assertThat(owners()).hasSize(1).doesNotContain(owner.id());
  }

  private Account signIn() throws Exception {
    AuthTestClient.TestUser user = auth.registerVerifiedUser();
    return new Account(orgs.userIdOf(user.email()), user, auth.loginOk(user).accessToken());
  }

  private Account join(String role) throws Exception {
    Account account = signIn();
    orgs.addMember(orgId, account.id(), role);
    return account;
  }

  private ResultActions transfer(Account actor, UUID newOwner) throws Exception {
    return orgs.call(
        actor.token(),
        HttpMethod.POST,
        "/api/orgs/" + orgId + "/ownership-transfer",
        Map.of("newOwnerId", newOwner.toString()));
  }

  private ResultActions reauthenticate(Account account, String password) throws Exception {
    return orgs.call(
        account.token(),
        HttpMethod.POST,
        "/api/sessions/current/reauthenticate",
        Map.of("password", password));
  }

  private ResultActions roleOf(Account account) throws Exception {
    return orgs.call(
        account.token(), HttpMethod.GET, "/api/orgs/" + orgId + "/me/permissions", null);
  }

  /** Simulates the 10-minute window passing for this session. */
  private void forgetRecentAuthentication(Account account) throws Exception {
    redis.delete("tb:recent-auth:" + AuthTestClient.sessionIdOf(account.token()));
  }

  private List<UUID> owners() {
    return orgs.ownerJdbc()
        .queryForList(
            "select user_id from memberships where org_id = ? and role = 'OWNER'",
            UUID.class,
            orgId);
  }
}
