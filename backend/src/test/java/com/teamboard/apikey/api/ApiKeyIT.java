package com.teamboard.apikey.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.common.crypto.TokenHashing;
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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** API keys: shown once, stored hashed, confined to their org and scopes, revocable. */
class ApiKeyIT extends AbstractIntegrationTest {

  private static final String KEY_FORMAT = "^tb_live_[a-z2-7]{12}_[a-z2-7]{52}$";

  @Autowired private MockMvc mockMvc;
  @Autowired private StringRedisTemplate redis;
  private final ObjectMapper json = new ObjectMapper();
  private OrgTestClient orgs;
  private ApiKeyTestClient keys;
  private String ownerToken;
  private UUID orgId;
  private UUID projectId;
  private UUID taskId;

  @BeforeEach
  void setUp() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    keys = new ApiKeyTestClient(mockMvc);
    ownerToken = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    orgId = orgs.createOrg(ownerToken, "Keyed Org");
    projectId = orgs.createProject(ownerToken, orgId);
    taskId = orgs.createTask(ownerToken, orgId, projectId);
  }

  @Test
  void shouldShowTheKeyOnce_andStoreOnlyItsHash() throws Exception {
    JsonNode created = keys.create(ownerToken, orgId, List.of("task:read"));
    String key = created.path("key").asText();
    String id = created.path("apiKey").path("id").asText();

    assertThat(key).matches(KEY_FORMAT);
    assertThat(created.path("apiKey").path("status").asText()).isEqualTo("ACTIVE");
    String listed =
        orgs.call(ownerToken, HttpMethod.GET, "/api/orgs/" + orgId + "/api-keys", null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(id))
            .andExpect(jsonPath("$.content[0].scopes[0]").value("task:read"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(listed).doesNotContain(key).doesNotContain(key.substring(21));
    Map<String, Object> row =
        orgs.ownerJdbc()
            .queryForMap("select prefix, key_hash from api_keys where id = ?::uuid", id);
    assertThat(row.get("key_hash")).isEqualTo(TokenHashing.sha256Hex(key));
    assertThat(key).startsWith("tb_live_" + row.get("prefix") + "_");
  }

  @Test
  void shouldActOnlyWithinItsScopes() throws Exception {
    String key = keys.createKey(ownerToken, orgId, List.of("project:read", "task:read"));

    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId + "/projects/" + projectId + "/tasks")
        .andExpect(status().isOk());
    keys.call(key, HttpMethod.DELETE, "/api/orgs/" + orgId + "/tasks/" + taskId)
        .andExpect(status().isForbidden());
    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId + "/members")
        .andExpect(status().isForbidden());
    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId + "/me/permissions")
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldReportOnlyItsScopes_asItsPermissions() throws Exception {
    String key = keys.createKey(ownerToken, orgId, List.of("org:read", "task:read"));

    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId + "/me/permissions")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.permissions.length()").value(2))
        .andExpect(jsonPath("$.permissions[0]").value("org:read"))
        .andExpect(jsonPath("$.permissions[1]").value("task:read"));
  }

  @Test
  void shouldReturn404_whenUsedOnAnotherOrg() throws Exception {
    String key = keys.createKey(ownerToken, orgId, List.of("org:read", "project:read"));
    UUID otherOrg = orgs.createOrg(ownerToken, "Same Owner, Other Org");

    keys.call(key, HttpMethod.GET, "/api/orgs/" + otherOrg).andExpect(status().isNotFound());
    keys.call(key, HttpMethod.GET, "/api/orgs/" + otherOrg + "/projects")
        .andExpect(status().isNotFound());
    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId).andExpect(status().isOk());
  }

  @Test
  void shouldStopWorkingImmediately_whenRevoked() throws Exception {
    JsonNode created = keys.create(ownerToken, orgId, List.of("org:read"));
    String key = created.path("key").asText();
    String id = created.path("apiKey").path("id").asText();
    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId).andExpect(status().isOk());

    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/api-keys/" + id, null)
        .andExpect(status().isNoContent());

    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId).andExpect(status().isUnauthorized());
    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/api-keys/" + id, null)
        .andExpect(status().isNoContent());
    orgs.call(ownerToken, HttpMethod.GET, "/api/orgs/" + orgId + "/api-keys", null)
        .andExpect(jsonPath("$.content[0].status").value("REVOKED"));
  }

  @Test
  void shouldReject_anExpiredKey() throws Exception {
    JsonNode created = keys.create(ownerToken, orgId, List.of("org:read"));
    String key = created.path("key").asText();
    orgs.ownerJdbc()
        .update(
            "update api_keys set created_at = now() - interval '2 days',"
                + " expires_at = now() - interval '1 day' where id = ?::uuid",
            created.path("apiKey").path("id").asText());

    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldAnswerIdentically_forEveryKindOfBadKey() throws Exception {
    String key = keys.createKey(ownerToken, orgId, List.of("org:read"));
    String wrongSecret = key.substring(0, key.length() - 4) + "aaaa";
    String unknownPrefix = "tb_live_aaaaaaaaaaaa_" + key.substring(21);
    String path = "/api/orgs/" + orgId;

    for (String bad : List.of(wrongSecret, unknownPrefix, "tb_live_short", "Bearer x", "")) {
      keys.call(bad, HttpMethod.GET, path)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.title").value("Unauthorized"));
    }
  }

  @Test
  void shouldNeverReachAccountLevelEndpoints() throws Exception {
    String key =
        keys.createKey(
            ownerToken, orgId, List.of("org:read", "org:update", "member:read", "audit:read"));

    for (String path :
        List.of("/api/users/me", "/api/orgs", "/api/sessions", "/api/users/me/mfa")) {
      keys.call(key, HttpMethod.GET, path).andExpect(status().isForbidden());
    }
    mockMvc
        .perform(
            post("/api/orgs")
                .header(ApiKeyTestClient.HEADER, key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name", "By Key"))))
        .andExpect(status().isForbidden());
    keys.call(key, HttpMethod.GET, "/api/admin/users").andExpect(status().isForbidden());
  }

  @Test
  void shouldNotManageKeys_orPerformSudoActions() throws Exception {
    String key = keys.createKey(ownerToken, orgId, List.of("org:read"));

    keys.call(key, HttpMethod.GET, "/api/orgs/" + orgId + "/api-keys")
        .andExpect(status().isForbidden());
    keys.call(key, HttpMethod.DELETE, "/api/orgs/" + orgId).andExpect(status().isForbidden());
  }

  @Test
  void shouldRefuse_bothAKeyAndABearerToken() throws Exception {
    String key = keys.createKey(ownerToken, orgId, List.of("org:read"));

    mockMvc
        .perform(
            AuthTestClient.bearer(get("/api/orgs/" + orgId), ownerToken)
                .header(ApiKeyTestClient.HEADER, key))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRefuseScopes_thatAreUnknownOrNonDelegable() throws Exception {
    for (List<String> scopes :
        List.of(
            List.of("task:read", "task:fly"),
            List.of("apikey:manage"),
            List.of("org:delete"),
            List.of("org:transfer-ownership"))) {
      keys.createRequest(ownerToken, orgId, scopes)
          .andExpect(status().isBadRequest())
          .andExpect(problemType("invalid-api-key-scope"));
    }
    keys.createRequest(ownerToken, orgId, List.of()).andExpect(status().isBadRequest());
  }

  @Test
  void shouldRequireSudoModeAndTheManagePermission_toCreate() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    AuthTestClient.TestUser member = auth.registerVerifiedUser();
    orgs.addMember(orgId, member.email(), "MEMBER");
    String memberToken = auth.loginOk(member).accessToken();
    keys.createRequest(memberToken, orgId, List.of("task:read")).andExpect(status().isForbidden());

    redis.delete("tb:recent-auth:" + AuthTestClient.sessionIdOf(ownerToken));

    keys.createRequest(ownerToken, orgId, List.of("task:read"))
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
  }

  @Test
  void shouldFollowItsCreatorsCurrentRole() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    AuthTestClient.TestUser admin = auth.registerVerifiedUser();
    orgs.addMember(orgId, admin.email(), "ADMIN");
    UUID adminId = orgs.userIdOf(admin.email());
    String adminKey =
        keys.createKey(auth.loginOk(admin).accessToken(), orgId, List.of("project:create"));
    String projects = "/api/orgs/" + orgId + "/projects";
    keys.postJson(adminKey, projects, Map.of("name", "P", "description", "", "archived", false))
        .andExpect(status().isCreated());

    orgs.call(
            ownerToken,
            HttpMethod.PATCH,
            "/api/orgs/" + orgId + "/members/" + adminId,
            Map.of("role", "MEMBER"))
        .andExpect(status().isOk());
    keys.postJson(adminKey, projects, Map.of("name", "P", "description", "", "archived", false))
        .andExpect(status().isForbidden());

    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/members/" + adminId, null)
        .andExpect(status().isNoContent());
    keys.call(adminKey, HttpMethod.GET, "/api/orgs/" + orgId).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRecordLastUse_andActAsItsCreator() throws Exception {
    JsonNode created = keys.create(ownerToken, orgId, List.of("task:create", "task:read"));
    String key = created.path("key").asText();
    UUID ownerId =
        UUID.fromString(
            json.readTree(
                    orgs.call(ownerToken, HttpMethod.GET, "/api/users/me", null)
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .path("id")
                .asText());

    keys.postJson(
            key,
            "/api/orgs/" + orgId + "/projects/" + projectId + "/tasks",
            Map.of("title", "From CI", "description", ""))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.createdBy").value(ownerId.toString()));

    assertThat(
            orgs.ownerJdbc()
                .queryForObject(
                    "select last_used_at is not null from api_keys where id = ?::uuid",
                    Boolean.class,
                    created.path("apiKey").path("id").asText()))
        .isTrue();
  }

  @Test
  void shouldRevokeOnlyKeysOfItsOwnOrg() throws Exception {
    UUID otherOrg = orgs.createOrg(ownerToken, "Second Org");
    String otherKeyId =
        keys.create(ownerToken, otherOrg, List.of("org:read")).path("apiKey").path("id").asText();

    mockMvc
        .perform(
            AuthTestClient.bearer(
                delete("/api/orgs/" + orgId + "/api-keys/" + otherKeyId), ownerToken))
        .andExpect(status().isNotFound())
        .andExpect(problemType("api-key-not-found"));
  }
}
