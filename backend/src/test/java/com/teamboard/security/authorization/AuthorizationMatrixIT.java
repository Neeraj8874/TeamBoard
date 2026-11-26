package com.teamboard.security.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.apikey.application.ApiKeyGenerator;
import com.teamboard.apikey.domain.ApiKeyCredential;
import com.teamboard.apikey.domain.ApiKeyScopes;
import com.teamboard.membership.domain.Permission;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.ApiKeyTestClient;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Every org-scoped endpoint × every caller type (each role, a non-member, anonymous, and API keys
 * with and without the needed scope), asserting the exact status. Each case seeds fresh resources
 * so destructive cases stay independent.
 *
 * <p>Expectations: a role in {@code allowed} gets the success status; another member gets 403; a
 * non-member gets 404 (the org is invisible to them); an anonymous caller gets 401.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthorizationMatrixIT extends AbstractIntegrationTest {

  private static final List<AuthorizationMatrix.Endpoint> ENDPOINTS = AuthorizationMatrix.ENDPOINTS;

  @Autowired private MockMvc mockMvc;
  private final ObjectMapper json = new ObjectMapper();
  private final Map<AuthorizationMatrix.Caller, String> tokens =
      new EnumMap<>(AuthorizationMatrix.Caller.class);
  private OrgTestClient orgs;
  private UUID orgId;

  @BeforeAll
  void createOrgWithOneUserPerRole() throws Exception {
    orgs = new OrgTestClient(mockMvc);
    AuthTestClient auth = new AuthTestClient(mockMvc);
    for (AuthorizationMatrix.Caller caller :
        List.of(
            AuthorizationMatrix.Caller.OWNER,
            AuthorizationMatrix.Caller.ADMIN,
            AuthorizationMatrix.Caller.MEMBER,
            AuthorizationMatrix.Caller.VIEWER,
            AuthorizationMatrix.Caller.NON_MEMBER)) {
      AuthTestClient.TestUser user = auth.registerVerifiedUser();
      tokens.put(caller, auth.loginOk(user).accessToken());
      if (caller == AuthorizationMatrix.Caller.OWNER) {
        orgId = orgs.createOrg(tokens.get(caller), "Matrix Org");
      } else if (caller != AuthorizationMatrix.Caller.NON_MEMBER) {
        orgs.addMember(orgId, user.email(), caller.name());
      }
    }
    // The outsider is a real tenant of its own: being authenticated must not be enough.
    orgs.createOrg(tokens.get(AuthorizationMatrix.Caller.NON_MEMBER), "Outsider Org");
    createApiKeys();
  }

  /** Two keys made by the OWNER: every delegable scope, and only {@code org:read}. */
  private void createApiKeys() throws Exception {
    ApiKeyTestClient keys = new ApiKeyTestClient(mockMvc);
    String owner = tokens.get(AuthorizationMatrix.Caller.OWNER);
    List<String> delegable =
        Arrays.stream(Permission.values())
            .filter(permission -> !ApiKeyScopes.NON_DELEGABLE.contains(permission))
            .map(Permission::code)
            .toList();
    tokens.put(AuthorizationMatrix.Caller.API_KEY_SCOPED, keys.createKey(owner, orgId, delegable));
    tokens.put(
        AuthorizationMatrix.Caller.API_KEY_UNSCOPED,
        keys.createKey(owner, orgId, List.of(AuthorizationMatrix.UNSCOPED_KEY_SCOPE.code())));
  }

  Stream<Arguments> matrix() {
    List<Arguments> cases = new ArrayList<>();
    for (AuthorizationMatrix.Endpoint endpoint : ENDPOINTS) {
      for (AuthorizationMatrix.Caller caller : AuthorizationMatrix.Caller.values()) {
        cases.add(Arguments.of(endpoint.name(), caller, endpoint));
      }
    }
    return cases.stream();
  }

  @ParameterizedTest(name = "{0} as {1}")
  @MethodSource("matrix")
  void shouldEnforceTheRolePermissionMatrix(
      String name, AuthorizationMatrix.Caller caller, AuthorizationMatrix.Endpoint endpoint)
      throws Exception {
    String path = seed(endpoint);
    MockHttpServletRequestBuilder request = request(endpoint.method(), path);
    if (caller.isApiKey()) {
      request.header(ApiKeyTestClient.HEADER, tokens.get(caller));
    } else if (caller != AuthorizationMatrix.Caller.ANONYMOUS) {
      request = AuthTestClient.bearer(request, tokens.get(caller));
    }
    if (endpoint.body() != null) {
      request
          .contentType(MediaType.APPLICATION_JSON)
          .content(json.writeValueAsString(endpoint.body()));
    }

    int status = mockMvc.perform(request).andReturn().getResponse().getStatus();

    assertThat(status).as("%s as %s", name, caller).isEqualTo(expected(endpoint, caller));
  }

  private static int expected(
      AuthorizationMatrix.Endpoint endpoint, AuthorizationMatrix.Caller caller) {
    return switch (caller) {
      case ANONYMOUS -> 401;
      case NON_MEMBER -> 404;
      case API_KEY_SCOPED -> keyExpectation(endpoint, !isNonDelegable(endpoint));
      case API_KEY_UNSCOPED ->
          keyExpectation(endpoint, endpoint.permission() == AuthorizationMatrix.UNSCOPED_KEY_SCOPE);
      default -> endpoint.allowed().contains(caller) ? endpoint.success() : 403;
    };
  }

  /** Keys act as the OWNER who made them, limited to their scopes. */
  private static int keyExpectation(AuthorizationMatrix.Endpoint endpoint, boolean inScope) {
    return inScope ? expected(endpoint, AuthorizationMatrix.Caller.OWNER) : 403;
  }

  private static boolean isNonDelegable(AuthorizationMatrix.Endpoint endpoint) {
    return ApiKeyScopes.NON_DELEGABLE.contains(endpoint.permission());
  }

  private String seed(AuthorizationMatrix.Endpoint endpoint) throws Exception {
    String path = endpoint.path().replace("{org}", orgId.toString());
    return switch (endpoint.seed()) {
      case NOTHING -> path;
      case TARGET_MEMBER -> path.replace("{target}", newMember().toString());
      case INVITATION ->
          path.replace(
              "{invitation}",
              orgs.invite(
                      tokens.get(AuthorizationMatrix.Caller.OWNER),
                      orgId,
                      AuthTestClient.uniqueEmail(),
                      "MEMBER")
                  .toString());
      case API_KEY -> path.replace("{apikey}", insertApiKey().toString());
      default -> seedContent(endpoint, path);
    };
  }

  /** An active key inserted directly (creating one through the API needs sudo mode). */
  private UUID insertApiKey() {
    UUID id = UUID.randomUUID();
    ApiKeyCredential credential = new ApiKeyGenerator().newCredential();
    orgs.ownerJdbc()
        .update(
            "insert into api_keys (id, org_id, name, prefix, key_hash, scopes, created_by,"
                + " created_at) select ?, ?, 'seeded', ?, ?, array['org:read'], owner_id, now()"
                + " from organizations where id = ?",
            id,
            orgId,
            credential.prefix(),
            credential.hash(),
            orgId);
    return id;
  }

  private UUID newMember() {
    UUID target = orgs.addUser();
    orgs.addMember(orgId, target, "MEMBER");
    return target;
  }

  private String seedContent(AuthorizationMatrix.Endpoint endpoint, String orgPath)
      throws Exception {
    String owner = tokens.get(AuthorizationMatrix.Caller.OWNER);
    String member = tokens.get(AuthorizationMatrix.Caller.MEMBER);
    UUID project = orgs.createProject(owner, orgId);
    String path = orgPath.replace("{project}", project.toString());
    if (endpoint.seed() == AuthorizationMatrix.Seed.PROJECT) {
      return path;
    }
    String taskCreator =
        endpoint.seed() == AuthorizationMatrix.Seed.TASK_BY_MEMBER ? member : owner;
    UUID task = orgs.createTask(taskCreator, orgId, project);
    path = path.replace("{task}", task.toString());
    if (endpoint.seed() == AuthorizationMatrix.Seed.TASK_BY_OWNER
        || endpoint.seed() == AuthorizationMatrix.Seed.TASK_BY_MEMBER) {
      return path;
    }
    String commentAuthor =
        endpoint.seed() == AuthorizationMatrix.Seed.COMMENT_BY_MEMBER ? member : owner;
    return path.replace("{comment}", orgs.createComment(commentAuthor, orgId, task).toString());
  }
}
