package com.teamboard.security.attack;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Mass assignment across the API: a privileged field smuggled into any request body (`role`,
 * `orgId`, `isSuperAdmin`, `createdBy`, `ownerId`, `scopes` holders' ids, …) is rejected with 400
 * before anything happens, because request records declare only client-settable fields and unknown
 * properties fail deserialisation.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MassAssignmentIT extends AbstractIntegrationTest {

  private static final List<String> PRIVILEGED_FIELDS =
      List.of(
          "role", "orgId", "isSuperAdmin", "superAdmin", "createdBy", "ownerId", "userId", "id");

  /** What an attacker would want; any other field gets a random id. */
  private static final Map<String, Object> PRIVILEGED_VALUES =
      Map.of("role", "OWNER", "isSuperAdmin", true, "superAdmin", true);

  @Autowired private MockMvc mockMvc;
  private OrgTestClient orgs;
  private String token;
  private UUID orgId;
  private UUID projectId;
  private UUID taskId;
  private UUID memberId;

  @BeforeAll
  void createOrg() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    token = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    orgId = orgs.createOrg(token, "Mass Assignment Org");
    projectId = orgs.createProject(token, orgId);
    taskId = orgs.createTask(token, orgId, projectId);
    memberId = orgs.addUser();
    orgs.addMember(orgId, memberId, "MEMBER");
  }

  private static Map<String, Object> tampered(Map<String, Object> validBody, String field) {
    Map<String, Object> body = new HashMap<>(validBody);
    body.put(field, privilegedValue(field));
    return body;
  }

  private static Object privilegedValue(String field) {
    return PRIVILEGED_VALUES.getOrDefault(field, UUID.randomUUID().toString());
  }

  /** Every authenticated endpoint with a body, with a valid body to tamper with. */
  Stream<Arguments> endpoints() {
    return Stream.concat(orgEndpoints(), accountEndpoints());
  }

  private Stream<Arguments> orgEndpoints() {
    String org = "/api/orgs/" + orgId;
    return Stream.of(
        Arguments.of(HttpMethod.PATCH, org, Map.of("name", "X")),
        Arguments.of(HttpMethod.POST, org + "/projects", Map.of("name", "P", "description", "")),
        Arguments.of(
            HttpMethod.POST,
            org + "/projects/" + projectId + "/tasks",
            Map.of("title", "T", "description", "")),
        Arguments.of(
            HttpMethod.PUT,
            org + "/tasks/" + taskId,
            Map.of("title", "T", "description", "", "status", "TODO", "version", 0)),
        Arguments.of(HttpMethod.POST, org + "/tasks/" + taskId + "/comments", Map.of("body", "b")),
        Arguments.of(HttpMethod.PATCH, org + "/members/" + memberId, Map.of("role", "VIEWER")),
        Arguments.of(
            HttpMethod.POST,
            org + "/invitations",
            Map.of("email", "x@example.com", "role", "MEMBER")),
        Arguments.of(
            HttpMethod.POST,
            org + "/api-keys",
            Map.of("name", "k", "scopes", List.of("task:read"))));
  }

  private Stream<Arguments> accountEndpoints() {
    return Stream.of(
        Arguments.of(HttpMethod.POST, "/api/orgs", Map.of("name", "X")),
        Arguments.of(
            HttpMethod.PUT,
            "/api/users/me/password",
            Map.of("newPassword", "a-long-new-password-1")),
        Arguments.of(
            HttpMethod.POST, "/api/users/me/email-change", Map.of("newEmail", "n@example.com")),
        Arguments.of(
            HttpMethod.POST,
            "/api/admin/users/" + memberId + "/impersonation",
            Map.of("reason", "Support ticket 1234")));
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("endpoints")
  void shouldRejectPrivilegedFields_inEveryRequestBody(
      HttpMethod method, String path, Map<String, Object> validBody) throws Exception {
    for (String field : PRIVILEGED_FIELDS) {
      if (validBody.containsKey(field)) {
        continue;
      }
      int status =
          orgs.call(token, method, path, tampered(validBody, field))
              .andReturn()
              .getResponse()
              .getStatus();

      assertThat(status).as("%s %s with %s", method, path, field).isEqualTo(400);
    }
  }
}
