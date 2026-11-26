package com.teamboard.admin.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Super-admin access, impersonation and the restricted Actuator endpoints. */
class ImpersonationIT extends AbstractIntegrationTest {

  private static final String REASON = "Support ticket #4711: board looks empty";

  @Autowired private MockMvc mockMvc;
  @Autowired private StringRedisTemplate redis;
  private final ObjectMapper json = new ObjectMapper();
  private AuthTestClient auth;
  private OrgTestClient orgs;
  private UUID adminId;
  private String adminToken;
  private UUID targetId;
  private String targetToken;
  private UUID orgId;

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    AuthTestClient.TestUser admin = auth.registerVerifiedUser();
    makeSuperAdmin(admin.email());
    adminId = orgs.userIdOf(admin.email());
    adminToken = auth.loginOk(admin).accessToken();
    AuthTestClient.TestUser target = auth.registerVerifiedUser();
    targetId = orgs.userIdOf(target.email());
    targetToken = auth.loginOk(target).accessToken();
    orgId = orgs.createOrg(targetToken, "Target's Org");
  }

  @Test
  void shouldActAsTheUser_forAtMostThirtyMinutes() throws Exception {
    JsonNode started = startOk(targetId);
    String token = started.path("accessToken").asText();

    orgs.call(token, HttpMethod.GET, "/api/users/me", null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(targetId.toString()));
    orgs.call(token, HttpMethod.GET, "/api/orgs/" + orgId + "/projects", null)
        .andExpect(status().isOk());
    JsonNode claims = claimsOf(token);
    assertThat(claims.path("sub").asText()).isEqualTo(targetId.toString());
    assertThat(claims.path("act").path("sub").asText()).isEqualTo(adminId.toString());
    assertThat(claims.path("exp").asLong() - claims.path("iat").asLong())
        .isLessThanOrEqualTo(Duration.ofMinutes(30).toSeconds());
    assertThat(Instant.parse(started.path("expiresAt").asText()))
        .isBefore(Instant.now().plus(Duration.ofMinutes(31)));
  }

  @Test
  void shouldCloseEverySecuritySetting_toTheImpersonator() throws Exception {
    String token = startOk(targetId).path("accessToken").asText();
    List<Object[]> settings = securitySettings();

    for (Object[] setting : settings) {
      orgs.call(token, (HttpMethod) setting[0], (String) setting[1], setting[2])
          .andExpect(status().isForbidden())
          .andExpect(problemType("not-allowed-while-impersonating"));
    }
    orgs.call(token, HttpMethod.GET, "/api/admin/users", null).andExpect(status().isForbidden());
  }

  @Test
  void shouldAuditTheStartAndEveryRequest_withTheImpersonator() throws Exception {
    String token = startOk(targetId).path("accessToken").asText();
    UUID project = orgs.createProject(token, orgId);
    orgs.call(token, HttpMethod.DELETE, "/api/orgs/" + orgId + "/projects/" + project, null)
        .andExpect(status().isNoContent());
    orgs.call(token, HttpMethod.GET, "/api/sessions", null).andExpect(status().isForbidden());

    Map<String, Object> started =
        orgs.ownerJdbc()
            .queryForMap(
                "select actor_user_id, resource_id, metadata ->> 'reason' as reason, org_id"
                    + " from audit_log where action = 'IMPERSONATION_STARTED' and resource_id = ?",
                targetId.toString());
    assertThat(started.get("actor_user_id")).isEqualTo(adminId);
    assertThat(started.get("reason")).isEqualTo(REASON);
    assertThat(started.get("org_id")).isNull();
    Map<String, Object> deleted =
        orgs.ownerJdbc()
            .queryForMap(
                "select actor_user_id, impersonator_id from audit_log"
                    + " where action = 'PROJECT_DELETED' and resource_id = ?",
                project.toString());
    assertThat(deleted.get("actor_user_id")).isEqualTo(targetId);
    assertThat(deleted.get("impersonator_id")).isEqualTo(adminId);
    assertThat(impersonatedRequests()).containsExactly("POST 201", "DELETE 204", "GET 403");
  }

  @Test
  void shouldDescribeAndEnd_theCurrentImpersonation() throws Exception {
    String token = startOk(targetId).path("accessToken").asText();

    orgs.call(token, HttpMethod.GET, "/api/impersonation/current", null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userId").value(targetId.toString()))
        .andExpect(jsonPath("$.impersonatorId").value(adminId.toString()));
    orgs.call(targetToken, HttpMethod.GET, "/api/impersonation/current", null)
        .andExpect(status().isNotFound())
        .andExpect(problemType("not-impersonating"));

    orgs.call(token, HttpMethod.DELETE, "/api/impersonation/current", null)
        .andExpect(status().isNoContent());

    orgs.call(token, HttpMethod.GET, "/api/users/me", null).andExpect(status().isUnauthorized());
    orgs.call(targetToken, HttpMethod.GET, "/api/users/me", null).andExpect(status().isOk());
    assertThat(
            orgs.ownerJdbc()
                .queryForObject(
                    "select count(*) from audit_log where action = 'IMPERSONATION_ENDED'"
                        + " and impersonator_id = ?",
                    Long.class,
                    adminId))
        .isEqualTo(1);
  }

  @Test
  void shouldEndWithTheSuperAdminsOwnSession() throws Exception {
    String token = startOk(targetId).path("accessToken").asText();

    orgs.call(adminToken, HttpMethod.DELETE, "/api/sessions/current", null)
        .andExpect(status().isNoContent());

    orgs.call(token, HttpMethod.GET, "/api/users/me", null).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRequireAReason_andSudoMode() throws Exception {
    start(targetId, Map.of()).andExpect(status().isBadRequest());
    start(targetId, Map.of("reason", "short")).andExpect(status().isBadRequest());

    redis.delete("tb:recent-auth:" + AuthTestClient.sessionIdOf(adminToken));

    start(targetId, Map.of("reason", REASON))
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
  }

  @Test
  void shouldRefuseToImpersonate_oneselfAnotherSuperAdminOrNobody() throws Exception {
    AuthTestClient.TestUser other = auth.registerVerifiedUser();
    makeSuperAdmin(other.email());

    start(adminId, Map.of("reason", REASON))
        .andExpect(status().isForbidden())
        .andExpect(problemType("cannot-impersonate-self"));
    start(orgs.userIdOf(other.email()), Map.of("reason", REASON))
        .andExpect(status().isForbidden())
        .andExpect(problemType("cannot-impersonate-super-admin"));
    start(UUID.randomUUID(), Map.of("reason", REASON))
        .andExpect(status().isNotFound())
        .andExpect(problemType("user-not-found"));
  }

  /** Method, path and a valid body of every security-settings endpoint. */
  private List<Object[]> securitySettings() {
    return List.of(
        new Object[] {HttpMethod.GET, "/api/sessions", null},
        new Object[] {HttpMethod.DELETE, "/api/sessions", null},
        new Object[] {
          HttpMethod.POST, "/api/sessions/current/reauthenticate", Map.of("password", "x")
        },
        new Object[] {HttpMethod.GET, "/api/users/me/mfa", null},
        new Object[] {HttpMethod.POST, "/api/users/me/mfa/enrollment", null},
        new Object[] {HttpMethod.GET, "/api/users/me/oauth-accounts", null},
        new Object[] {
          HttpMethod.PUT, "/api/users/me/password", Map.of("newPassword", "a-brand-new-password-42")
        },
        new Object[] {
          HttpMethod.POST, "/api/users/me/email-change", Map.of("newEmail", "x@example.com")
        },
        new Object[] {HttpMethod.GET, "/api/orgs/" + orgId + "/api-keys", null},
        new Object[] {
          HttpMethod.POST,
          "/api/orgs/" + orgId + "/api-keys",
          Map.of("name", "k", "scopes", List.of("org:read"))
        },
        new Object[] {HttpMethod.DELETE, "/api/orgs/" + orgId, null},
        new Object[] {HttpMethod.POST, "/api/invitations/accept", Map.of("token", "x".repeat(43))});
  }

  /** "METHOD status" of every request audited for this test's super-admin, oldest first. */
  private List<String> impersonatedRequests() {
    return orgs.ownerJdbc()
        .queryForList(
            "select (metadata ->> 'method') || ' ' || (metadata ->> 'status')"
                + " from audit_log where action = 'IMPERSONATED_REQUEST'"
                + " and impersonator_id = ? order by created_at",
            String.class,
            adminId);
  }

  private JsonNode startOk(UUID userId) throws Exception {
    String body =
        start(userId, Map.of("reason", REASON))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(body);
  }

  private ResultActions start(UUID userId, Map<String, Object> body) throws Exception {
    return orgs.call(
        adminToken, HttpMethod.POST, "/api/admin/users/" + userId + "/impersonation", body);
  }

  private void makeSuperAdmin(String email) {
    orgs.ownerJdbc().update("update users set is_super_admin = true where email = ?", email);
  }

  private JsonNode claimsOf(String token) throws Exception {
    return json.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
  }
}
