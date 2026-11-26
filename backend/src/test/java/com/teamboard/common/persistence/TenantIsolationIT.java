package com.teamboard.common.persistence;

import static com.teamboard.support.AuthTestClient.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.common.tenant.TenantContext;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import jakarta.persistence.EntityManager;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cross-tenant attacks. Org A's owner knows the ids of org B's project, task and comment (ids leak:
 * in logs, screenshots, URLs). Every attempt must look exactly like a request for a non-existent
 * id, and the database must refuse even when the application's own filtering is bypassed.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TenantIsolationIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private TransactionTemplate transactions;
  @Autowired private EntityManager entityManager;

  private String tokenA;
  private UUID orgA;
  private UUID orgB;
  private UUID projectA;
  private UUID projectB;
  private UUID taskA;
  private UUID taskB;
  private UUID commentB;
  private UUID userB;
  private UUID invitationB;

  @BeforeAll
  void createTwoTenants() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    OrgTestClient orgs = new OrgTestClient(mockMvc);
    tokenA = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    AuthTestClient.TestUser b = auth.registerVerifiedUser();
    String tokenB = auth.loginOk(b).accessToken();
    orgA = orgs.createOrg(tokenA, "Org A");
    orgB = orgs.createOrg(tokenB, "Org B");
    projectA = orgs.createProject(tokenA, orgA);
    taskA = orgs.createTask(tokenA, orgA, projectA);
    projectB = orgs.createProject(tokenB, orgB);
    taskB = orgs.createTask(tokenB, orgB, projectB);
    commentB = orgs.createComment(tokenB, orgB, taskB);
    invitationB = orgs.invite(tokenB, orgB, AuthTestClient.uniqueEmail(), "MEMBER");
    userB =
        UUID.fromString(
            orgs.ownerJdbc()
                .queryForObject(
                    "select id::text from users where email = ?", String.class, b.email()));
  }

  @Test
  void shouldReturn404_whenTaskBelongsToAnotherOrg() throws Exception {
    mockMvc
        .perform(bearer(get("/api/orgs/" + orgA + "/tasks/" + taskB), tokenA))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:task-not-found"));
  }

  @Test
  void shouldReturn404_whenProjectOrCommentBelongsToAnotherOrg() throws Exception {
    mockMvc
        .perform(bearer(get("/api/orgs/" + orgA + "/projects/" + projectB), tokenA))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(bearer(delete("/api/orgs/" + orgA + "/comments/" + commentB), tokenA))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(bearer(get("/api/orgs/" + orgA + "/tasks/" + taskB + "/comments"), tokenA))
        .andExpect(status().isNotFound());
  }

  @Test
  void shouldReturn404_whenWritingToAnotherOrgsResources() throws Exception {
    mockMvc
        .perform(
            bearer(put("/api/orgs/" + orgA + "/tasks/" + taskB), tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"title\":\"x\",\"description\":\"\",\"status\":\"DONE\",\"version\":0}"))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(bearer(delete("/api/orgs/" + orgA + "/projects/" + projectB), tokenA))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            bearer(post("/api/orgs/" + orgA + "/projects/" + projectB + "/tasks"), tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\",\"description\":\"\"}"))
        .andExpect(status().isNotFound());
  }

  @Test
  void shouldReturn404_forEveryPathOfAnOrgTheCallerDoesNotBelongTo() throws Exception {
    for (String path :
        List.of(
            "/api/orgs/" + orgB,
            "/api/orgs/" + orgB + "/me/permissions",
            "/api/orgs/" + orgB + "/members",
            "/api/orgs/" + orgB + "/tasks/" + taskB,
            "/api/orgs/" + UUID.randomUUID())) {
      mockMvc
          .perform(bearer(get(path), tokenA))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.type").value("urn:teamboard:problem:org-not-found"));
    }
  }

  @Test
  void shouldRejectAnAssigneeFromAnotherOrg() throws Exception {
    mockMvc
        .perform(
            bearer(post("/api/orgs/" + orgA + "/projects/" + projectA + "/tasks"), tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\",\"description\":\"\",\"assigneeId\":\"" + userB + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:invalid-assignee"));
  }

  @Test
  void shouldListOnlyTheCallersOrganizations() throws Exception {
    mockMvc
        .perform(bearer(get("/api/orgs"), tokenA))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value(orgA.toString()))
        .andExpect(jsonPath("$.content[0].role").value("OWNER"));
  }

  @Test
  void shouldHideOtherTenantsRows_evenFromRawSqlThatBypassesTheApplication() {
    List<String> visible =
        TenantContext.callAs(
            orgA, () -> transactions.execute(status -> nativeIds("select id::text from tasks")));

    assertThat(visible).contains(taskA.toString()).doesNotContain(taskB.toString());
  }

  @Test
  void shouldShowNothing_whenNoTenantIsBound() {
    Long count =
        transactions.execute(status ->
            ((Number)
                    entityManager.createNativeQuery("select count(*) from tasks").getSingleResult())
                .longValue());

    assertThat(count).isZero();
  }

  @Test
  void shouldRefuseToWriteIntoAnotherTenant_evenWithRawSql() {
    // An UPDATE of rows the policy hides affects nothing; an INSERT into another org is an error.
    Integer updatedInA =
        TenantContext.callAs(
            orgA,
            () ->
                transactions.execute(status ->
                    entityManager
                        .createNativeQuery("update tasks set title = 'pwned' where id = ?1")
                        .setParameter(1, taskB)
                        .executeUpdate()));
    assertThat(updatedInA).isZero();
    assertThatThrownBy(() ->
            TenantContext.callAs(
                orgA,
                () ->
                    transactions.execute(status ->
                        entityManager
                            .createNativeQuery(
                                "insert into projects (id, org_id, name, created_by, created_at, updated_at)"
                                    + " values (gen_random_uuid(), ?1, 'smuggled', ?2, now(), now())")
                            .setParameter(1, orgB)
                            .setParameter(2, userB)
                            .executeUpdate())))
        .hasStackTraceContaining("row-level security");
  }

  @Test
  void shouldHideAnotherTenantsInvitations_evenFromRawSql() {
    List<String> visible =
        TenantContext.callAs(
            orgA,
            () -> transactions.execute(status -> nativeIds("select id::text from invitations")));

    assertThat(visible).doesNotContain(invitationB.toString());
  }

  @Test
  void shouldNeverLetAUserWriteTheirMembershipOfAnotherOrg_fromTheWrongTenant() {
    // userB may READ their own membership in org B from anywhere (authorization needs it) ...
    List<String> readable =
        asUserBInOrgA(() ->
            nativeIds("select org_id::text from memberships where user_id = '" + userB + "'"));
    int[] written =
        asUserBInOrgA(() ->
            writeAll(
                "update memberships set role = 'VIEWER' where user_id = ?1",
                "delete from memberships where user_id = ?1",
                userB));

    assertThat(readable).containsExactly(orgB.toString());
    // ... but never change or delete it while another tenant is bound.
    assertThat(written).containsExactly(0, 0);
  }

  @Test
  void shouldNeverLetAMemberRenameOrDeleteTheirOrg_fromAnotherTenant() {
    int[] written =
        asUserBInOrgA(() ->
            writeAll(
                "update organizations set name = 'x' where id = ?1",
                "delete from organizations where id = ?1",
                orgB));

    assertThat(written).containsExactly(0, 0);
  }

  /** Runs {@code work} in a transaction as userB (a member of org B) with org A bound. */
  private <T> T asUserBInOrgA(Supplier<T> work) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(userB.toString(), null, List.of()));
    try {
      return TenantContext.callAs(orgA, () -> transactions.execute(status -> work.get()));
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  private int[] writeAll(String first, String second, UUID id) {
    return Arrays.stream(new String[] {first, second})
        .mapToInt(sql -> entityManager.createNativeQuery(sql).setParameter(1, id).executeUpdate())
        .toArray();
  }

  @Test
  void shouldResolveAnInvitationTokenToItsOrgOnly_throughTheNarrowFunction() {
    Object unknown =
        transactions.execute(status ->
            entityManager
                .createNativeQuery("select invitation_org_id(?1)")
                .setParameter(1, "0".repeat(64))
                .getSingleResult());

    assertThat(unknown).isNull();
  }

  @Test
  void shouldEnableTheHibernateTenantFilter_insideATenant() {
    Boolean enabled =
        TenantContext.callAs(
            orgA,
            () ->
                transactions.execute(status ->
                    entityManager
                            .unwrap(Session.class)
                            .getEnabledFilter(TenantScopedEntity.TENANT_FILTER)
                        != null));

    assertThat(enabled).isTrue();
  }

  @SuppressWarnings("unchecked")
  private List<String> nativeIds(String sql) {
    return entityManager.createNativeQuery(sql).getResultList();
  }
}
