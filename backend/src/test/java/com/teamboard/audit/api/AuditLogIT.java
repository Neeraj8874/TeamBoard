package com.teamboard.audit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.ApiKeyTestClient;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.web.servlet.MockMvc;

/** The audit log: what is recorded, who may read it, and that nobody can change it. */
class AuditLogIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private AuthTestClient auth;
  private OrgTestClient orgs;
  private AuthTestClient.TestUser owner;
  private UUID ownerId;
  private String ownerToken;
  private UUID orgId;

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    owner = auth.registerVerifiedUser();
    ownerId = orgs.userIdOf(owner.email());
    ownerToken = auth.loginOk(owner).accessToken();
    orgId = orgs.createOrg(ownerToken, "Audited Org");
  }

  @Test
  void shouldRecordFailedAndSuccessfulSignIns_onThePlatformLog() throws Exception {
    auth.login(owner.email(), "not-the-password-1").andExpect(status().isUnauthorized());

    List<Map<String, Object>> rows =
        orgs.ownerJdbc()
            .queryForList(
                "select action, org_id, ip from audit_log where actor_user_id = ?"
                    + " and action like 'LOGIN_%' order by created_at",
                ownerId);

    assertThat(rows)
        .extracting(row -> row.get("action"))
        .containsExactly("LOGIN_SUCCESS", "LOGIN_FAILURE");
    assertThat(rows)
        .allSatisfy(row -> {
          assertThat(row.get("org_id")).isNull();
          assertThat(row.get("ip")).isEqualTo(auth.clientIp());
        });
  }

  @Test
  void shouldRecordRoleChanges_withActorTargetAndRoles() throws Exception {
    UUID member = orgs.addUser();
    orgs.addMember(orgId, member, "VIEWER");

    orgs.call(
            ownerToken,
            HttpMethod.PATCH,
            "/api/orgs/" + orgId + "/members/" + member,
            Map.of("role", "MEMBER"))
        .andExpect(status().isOk());

    orgs.call(
            ownerToken,
            HttpMethod.GET,
            "/api/orgs/" + orgId + "/audit-log?action=MEMBER_ROLE_CHANGED",
            null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].orgId").value(orgId.toString()))
        .andExpect(jsonPath("$.content[0].actorUserId").value(ownerId.toString()))
        .andExpect(jsonPath("$.content[0].resourceType").value("user"))
        .andExpect(jsonPath("$.content[0].resourceId").value(member.toString()))
        .andExpect(jsonPath("$.content[0].metadata.previousRole").value("VIEWER"))
        .andExpect(jsonPath("$.content[0].metadata.newRole").value("MEMBER"))
        .andExpect(jsonPath("$.content[0].actorApiKeyId").doesNotExist())
        .andExpect(jsonPath("$.content[0].impersonatorId").doesNotExist());
  }

  @Test
  void shouldRecordDeletes_ofProjectsTasksAndComments() throws Exception {
    UUID project = orgs.createProject(ownerToken, orgId);
    UUID task = orgs.createTask(ownerToken, orgId, project);
    UUID comment = orgs.createComment(ownerToken, orgId, task);

    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/comments/" + comment, null)
        .andExpect(status().isNoContent());
    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/tasks/" + task, null)
        .andExpect(status().isNoContent());
    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/projects/" + project, null)
        .andExpect(status().isNoContent());

    assertThat(
            orgs.ownerJdbc()
                .queryForList(
                    "select action || ':' || resource_id from audit_log where org_id = ?"
                        + " and action like '%_DELETED' order by created_at",
                    String.class, orgId))
        .containsExactly(
            "COMMENT_DELETED:" + comment, "TASK_DELETED:" + task, "PROJECT_DELETED:" + project);
  }

  @Test
  void shouldRecordTheApiKey_asWellAsTheMemberItActsAs() throws Exception {
    ApiKeyTestClient keys = new ApiKeyTestClient(mockMvc);
    JsonNode created = keys.create(ownerToken, orgId, List.of("task:delete", "task:read"));
    UUID keyId = UUID.fromString(created.path("apiKey").path("id").asText());
    UUID task = orgs.createTask(ownerToken, orgId, orgs.createProject(ownerToken, orgId));

    keys.call(
            created.path("key").asText(),
            HttpMethod.DELETE,
            "/api/orgs/" + orgId + "/tasks/" + task)
        .andExpect(status().isNoContent());

    Map<String, Object> deleted =
        orgs.ownerJdbc()
            .queryForMap(
                "select actor_user_id, actor_api_key_id from audit_log"
                    + " where action = 'TASK_DELETED' and resource_id = ?",
                task.toString());
    assertThat(deleted.get("actor_api_key_id")).isEqualTo(keyId);
    assertThat(deleted.get("actor_user_id")).isEqualTo(ownerId);
    assertThat(
            orgs.ownerJdbc()
                .queryForObject(
                    "select metadata ->> 'scopes' from audit_log where action = 'API_KEY_CREATED'"
                        + " and resource_id = ?",
                    String.class,
                    keyId.toString()))
        .isEqualTo("task:delete,task:read");
  }

  @Test
  void shouldShowEachOrgOnlyItsOwnEntries() throws Exception {
    AuthTestClient.TestUser outsider = auth.registerVerifiedUser();
    String outsiderToken = auth.loginOk(outsider).accessToken();
    UUID otherOrg = orgs.createOrg(outsiderToken, "Other Org");
    orgs.call(ownerToken, HttpMethod.PATCH, "/api/orgs/" + orgId, Map.of("name", "Renamed"));
    UUID project = orgs.createProject(ownerToken, orgId);
    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/projects/" + project, null)
        .andExpect(status().isNoContent());

    orgs.call(outsiderToken, HttpMethod.GET, "/api/orgs/" + otherOrg + "/audit-log", null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));
    orgs.call(outsiderToken, HttpMethod.GET, "/api/orgs/" + orgId + "/audit-log", null)
        .andExpect(status().isNotFound());
    orgs.call(ownerToken, HttpMethod.GET, "/api/orgs/" + orgId + "/audit-log", null)
        .andExpect(jsonPath("$.content[0].action").value("PROJECT_DELETED"));
  }

  @Test
  void shouldRequireTheAuditReadPermission() throws Exception {
    AuthTestClient.TestUser admin = auth.registerVerifiedUser();
    AuthTestClient.TestUser member = auth.registerVerifiedUser();
    orgs.addMember(orgId, admin.email(), "ADMIN");
    orgs.addMember(orgId, member.email(), "MEMBER");
    String path = "/api/orgs/" + orgId + "/audit-log";

    orgs.call(auth.loginOk(admin).accessToken(), HttpMethod.GET, path, null)
        .andExpect(status().isOk());
    orgs.call(auth.loginOk(member).accessToken(), HttpMethod.GET, path, null)
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldFilterByTimeRange() throws Exception {
    String path = "/api/orgs/" + orgId + "/audit-log?action=PROJECT_DELETED";
    UUID project = orgs.createProject(ownerToken, orgId);
    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/projects/" + project, null)
        .andExpect(status().isNoContent());
    Instant now = Instant.now();

    orgs.call(ownerToken, HttpMethod.GET, path + "&from=" + now.minusSeconds(3600), null)
        .andExpect(jsonPath("$.totalElements").value(1));
    orgs.call(ownerToken, HttpMethod.GET, path + "&to=" + now.minusSeconds(3600), null)
        .andExpect(jsonPath("$.totalElements").value(0));
    orgs.call(ownerToken, HttpMethod.GET, path + "&from=yesterday", null)
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectUnknownFilterValues() throws Exception {
    orgs.call(
            ownerToken,
            HttpMethod.GET,
            "/api/orgs/" + orgId + "/audit-log?action=drop%20table",
            null)
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldBeAppendOnly_forTheRuntimeRoleAndEvenTheOwner() {
    JdbcTemplate app = appJdbc();
    for (String change :
        List.of(
            "update audit_log set action = 'TAMPERED'",
            "delete from audit_log",
            "truncate audit_log")) {
      assertThatThrownBy(() -> app.execute(change))
          .as(change)
          .isInstanceOf(DataAccessException.class)
          .rootCause()
          .hasMessageContaining("permission denied");
      assertThatThrownBy(() -> orgs.ownerJdbc().execute(change))
          .as("owner: " + change)
          .isInstanceOf(DataAccessException.class)
          .rootCause()
          .hasMessageContaining("append-only");
    }
  }

  @Test
  void shouldConfineTheRuntimeRole_toTheBoundOrg() throws Exception {
    UUID project = orgs.createProject(ownerToken, orgId);
    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/projects/" + project, null)
        .andExpect(status().isNoContent());
    JdbcTemplate app = appJdbc();
    String countOrgRows = "select count(*) from audit_log where org_id = ?";

    assertThat(app.queryForObject(countOrgRows, Long.class, orgId)).isZero();

    app.queryForObject(
        "select set_config('app.current_org_id', ?, false)", String.class, orgId.toString());
    assertThat(app.queryForObject(countOrgRows, Long.class, orgId)).isPositive();
    assertThat(
            app.queryForObject("select count(*) from audit_log where org_id is null", Long.class))
        .isZero();
    assertThatThrownBy(() ->
            app.update(
                "insert into audit_log (id, org_id, action, created_at)"
                    + " values (gen_random_uuid(), gen_random_uuid(), 'FORGED', now())"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("row-level security");
  }

  /** One connection as the runtime role, so session settings persist across statements. */
  private static JdbcTemplate appJdbc() {
    return new JdbcTemplate(
        new SingleConnectionDataSource(POSTGRES.getJdbcUrl(), APP_USER, APP_PASSWORD, true));
  }
}
