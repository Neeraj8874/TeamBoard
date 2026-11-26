package com.teamboard.admin.api;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.ApiKeyTestClient;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.MockMvc;

/** The super-admin API, the platform audit view and Actuator: super-admins only. */
class SuperAdminAccessIT extends AbstractIntegrationTest {

  private static final String REASON = "Support ticket #4711: board looks empty";

  @Autowired private MockMvc mockMvc;
  private final ObjectMapper json = new ObjectMapper();
  private OrgTestClient orgs;
  private UUID adminId;
  private String adminToken;
  private UUID targetId;
  private String targetToken;
  private UUID orgId;

  @BeforeEach
  void setUp() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    AuthTestClient.TestUser admin = auth.registerVerifiedUser();
    orgs.ownerJdbc()
        .update("update users set is_super_admin = true where email = ?", admin.email());
    adminId = orgs.userIdOf(admin.email());
    adminToken = auth.loginOk(admin).accessToken();
    AuthTestClient.TestUser target = auth.registerVerifiedUser();
    targetId = orgs.userIdOf(target.email());
    targetToken = auth.loginOk(target).accessToken();
    orgId = orgs.createOrg(targetToken, "Target's Org");
  }

  @Test
  void shouldShowTheSuperAdminTheirAuditView() throws Exception {
    startOk(targetId);

    orgs.call(adminToken, HttpMethod.GET, "/api/admin/audit-log?action=IMPERSONATION_STARTED", null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].resourceId").value(targetId.toString()));
    orgs.call(adminToken, HttpMethod.GET, "/api/admin/audit-log?orgId=" + orgId, null)
        .andExpect(status().isOk());
    orgs.call(targetToken, HttpMethod.GET, "/api/admin/audit-log", null)
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldKeepTheAdminApi_fromEveryoneElse() throws Exception {
    String key = new ApiKeyTestClient(mockMvc).createKey(targetToken, orgId, List.of("org:read"));

    orgs.call(targetToken, HttpMethod.GET, "/api/admin/users", null)
        .andExpect(status().isForbidden());
    orgs.call(
            targetToken,
            HttpMethod.POST,
            "/api/admin/users/" + adminId + "/impersonation",
            Map.of("reason", REASON))
        .andExpect(status().isForbidden());
    new ApiKeyTestClient(mockMvc)
        .call(key, HttpMethod.GET, "/api/admin/users")
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    orgs.call(adminToken, HttpMethod.GET, "/api/admin/users?email=" + "%25", null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));
    orgs.call(adminToken, HttpMethod.GET, "/api/admin/users/" + targetId, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.superAdmin").value(false));
  }

  @Test
  void shouldOpenActuator_onlyToSuperAdmins() throws Exception {
    String impersonation = startOk(targetId);

    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(AuthTestClient.bearer(get("/actuator/metrics"), targetToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(AuthTestClient.bearer(get("/actuator/metrics"), impersonation))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(AuthTestClient.bearer(get("/actuator/metrics"), adminToken))
        .andExpect(status().isOk());
  }

  @Test
  void shouldNeverLetTheRuntimeRoleGrantSuperAdmin() {
    JdbcTemplate app =
        new JdbcTemplate(
            new DriverManagerDataSource(POSTGRES.getJdbcUrl(), APP_USER, APP_PASSWORD));

    assertThatThrownBy(
            () -> app.update("update users set is_super_admin = true where id = ?", targetId))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(() ->
            app.update(
                "insert into users (id, email, name, created_at, updated_at, is_super_admin)"
                    + " values (gen_random_uuid(), 'root@example.com', 'r', now(), now(), true)"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
  }

  private String startOk(UUID userId) throws Exception {
    String body =
        orgs.call(
                adminToken,
                HttpMethod.POST,
                "/api/admin/users/" + userId + "/impersonation",
                Map.of("reason", REASON))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(body).path("accessToken").asText();
  }
}
