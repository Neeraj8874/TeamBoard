package com.teamboard.org.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Deleting an organization: owner only, sudo mode, everything in it gone, and no member keeps
 * access through a cached role. Not in the authorization matrix (a successful call would remove the
 * org every later case needs); each caller type is covered here instead.
 */
class OrganizationDeletionIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private StringRedisTemplate redis;
  private AuthTestClient auth;
  private OrgTestClient orgs;
  private UUID orgId;
  private String owner;

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    owner = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    orgId = orgs.createOrg(owner, "Doomed Org");
  }

  @Test
  void shouldDeleteTheOrgAndEverythingInIt() throws Exception {
    String member = join("MEMBER");
    UUID project = orgs.createProject(owner, orgId);
    UUID task = orgs.createTask(member, orgId, project);
    orgs.createComment(member, orgId, task);
    orgs.invite(owner, orgId, AuthTestClient.uniqueEmail(), "VIEWER");
    // Warm the member's role cache: deletion must evict it, not wait for the TTL.
    call(member, HttpMethod.GET, "").andExpect(status().isOk());

    deleteAs(owner).andExpect(status().isNoContent());

    call(member, HttpMethod.GET, "").andExpect(status().isNotFound());
    call(owner, HttpMethod.GET, "/projects").andExpect(status().isNotFound());
    for (String table :
        new String[] {
          "organizations", "memberships", "projects", "tasks", "comments", "invitations"
        }) {
      assertThat(rowsOf(table)).as(table).isZero();
    }
  }

  @Test
  void shouldAllowOnlyTheOwner() throws Exception {
    String admin = join("ADMIN");
    String member = join("MEMBER");
    String outsider = auth.loginOk(auth.registerVerifiedUser()).accessToken();

    deleteAs(admin).andExpect(status().isForbidden()).andExpect(problemType("access-denied"));
    deleteAs(member).andExpect(status().isForbidden()).andExpect(problemType("access-denied"));
    deleteAs(outsider).andExpect(status().isNotFound()).andExpect(problemType("org-not-found"));
    mockMvc.perform(anonymousDelete("/api/orgs/" + orgId)).andExpect(status().isUnauthorized());
    assertThat(rowsOf("organizations")).isOne();
  }

  @Test
  void shouldRequireARecentReauthentication() throws Exception {
    redis.delete("tb:recent-auth:" + AuthTestClient.sessionIdOf(owner));

    deleteAs(owner)
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
    assertThat(rowsOf("organizations")).isOne();
  }

  private String join(String role) throws Exception {
    AuthTestClient.TestUser user = auth.registerVerifiedUser();
    orgs.addMember(orgId, orgs.userIdOf(user.email()), role);
    return auth.loginOk(user).accessToken();
  }

  private ResultActions deleteAs(String token) throws Exception {
    return call(token, HttpMethod.DELETE, "");
  }

  private static MockHttpServletRequestBuilder anonymousDelete(String path) {
    return delete(path);
  }

  private ResultActions call(String token, HttpMethod method, String suffix) throws Exception {
    return orgs.call(token, method, "/api/orgs/" + orgId + suffix, null);
  }

  private int rowsOf(String table) {
    String column = "organizations".equals(table) ? "id" : "org_id";
    return orgs.ownerJdbc()
        .queryForObject(
            "select count(*) from " + table + " where " + column + " = ?", Integer.class, orgId);
  }
}
