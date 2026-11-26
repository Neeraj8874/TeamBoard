package com.teamboard.support;

import static com.teamboard.support.AuthTestClient.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Builds org fixtures through the API (as real users) plus one back door: adding users and members
 * directly as the schema owner. The real invitation flow is covered by {@code InvitationIT}; the
 * back door keeps the other suites fast. The owner role is not subject to RLS, which is exactly why
 * the application never uses it.
 */
public final class OrgTestClient {

  private final MockMvc mockMvc;
  private final ObjectMapper json = new ObjectMapper();
  private final JdbcTemplate owner;

  public OrgTestClient(MockMvc mockMvc) {
    this.mockMvc = mockMvc;
    this.owner = new JdbcTemplate(ownerDataSource());
  }

  /** Creates an org as the user holding {@code accessToken}; returns its id. */
  public UUID createOrg(String accessToken, String name) throws Exception {
    return idOf(postAs(accessToken, "/api/orgs", Map.of("name", name)));
  }

  public UUID createProject(String accessToken, UUID orgId) throws Exception {
    return idOf(
        postAs(
            accessToken,
            "/api/orgs/" + orgId + "/projects",
            Map.of("name", "Project " + UUID.randomUUID(), "description", "d", "archived", false)));
  }

  public UUID createTask(String accessToken, UUID orgId, UUID projectId) throws Exception {
    return idOf(
        postAs(
            accessToken,
            "/api/orgs/" + orgId + "/projects/" + projectId + "/tasks",
            Map.of("title", "Task", "description", "")));
  }

  public UUID createComment(String accessToken, UUID orgId, UUID taskId) throws Exception {
    return idOf(
        postAs(
            accessToken,
            "/api/orgs/" + orgId + "/tasks/" + taskId + "/comments",
            Map.of("body", "hello")));
  }

  /** Invites {@code email} as {@code role} through the API; returns the invitation id. */
  public UUID invite(String accessToken, UUID orgId, String email, String role) throws Exception {
    return idOf(
        postAs(
            accessToken,
            "/api/orgs/" + orgId + "/invitations",
            Map.of("email", email, "role", role)));
  }

  /** Inserts a verified user without a password (cannot log in); returns their id. */
  public UUID addUser() {
    UUID id = UUID.randomUUID();
    owner.update(
        "insert into users (id, email, name, email_verified_at, created_at, updated_at)"
            + " values (?, ?, 'Fixture User', now(), now(), now())",
        id,
        AuthTestClient.uniqueEmail());
    return id;
  }

  /** Adds an existing user to an org by id (test-only back door). */
  public void addMember(UUID orgId, UUID userId, String role) {
    owner.update(
        "insert into memberships (id, org_id, user_id, role, joined_at)"
            + " values (gen_random_uuid(), ?, ?, ?, now())",
        orgId,
        userId,
        role);
  }

  /** The id of the user registered with {@code email}. */
  public UUID userIdOf(String email) {
    return owner.queryForObject("select id from users where email = ?", UUID.class, email);
  }

  /** Adds a member directly in the database (test-only back door; bypasses RLS as owner). */
  public void addMember(UUID orgId, String email, String role) {
    owner.update(
        "insert into memberships (id, org_id, user_id, role, joined_at)"
            + " select gen_random_uuid(), ?, id, ?, now() from users where email = ?",
        orgId,
        role,
        email);
  }

  /** Any authenticated JSON request; {@code body} may be null. */
  public ResultActions call(String accessToken, HttpMethod method, String path, Object body)
      throws Exception {
    MockHttpServletRequestBuilder request = bearer(request(method, path), accessToken);
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }
    return mockMvc.perform(request);
  }

  /** Database access as the schema owner, bypassing RLS: for asserting raw table contents. */
  public JdbcTemplate ownerJdbc() {
    return owner;
  }

  private JsonNode postAs(String accessToken, String path, Object body) throws Exception {
    String response =
        mockMvc
            .perform(
                bearer(post(path), accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(response);
  }

  private static UUID idOf(JsonNode node) {
    return UUID.fromString(node.path("id").asText());
  }

  private static DataSource ownerDataSource() {
    return new DriverManagerDataSource(
        AbstractIntegrationTest.POSTGRES.getJdbcUrl(),
        AbstractIntegrationTest.OWNER_USER,
        AbstractIntegrationTest.OWNER_PASSWORD);
  }
}
