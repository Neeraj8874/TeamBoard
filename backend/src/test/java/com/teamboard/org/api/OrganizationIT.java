package com.teamboard.org.api;

import static com.teamboard.support.AuthTestClient.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.membership.domain.Permission;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class OrganizationIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private AuthTestClient auth;
  private OrgTestClient orgs;

  @BeforeEach
  void setUp() {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
  }

  @Test
  void shouldMakeTheCreatorOwner_withEveryPermission() throws Exception {
    String token = auth.loginOk(auth.registerVerifiedUser()).accessToken();

    UUID orgId = orgs.createOrg(token, "Acme Rockets!");

    mockMvc
        .perform(bearer(get("/api/orgs/" + orgId), token))
        .andExpect(jsonPath("$.name").value("Acme Rockets!"))
        .andExpect(
            jsonPath("$.slug")
                .value(org.hamcrest.Matchers.matchesPattern("^acme-rockets-[0-9a-f]{6}$")));
    mockMvc
        .perform(bearer(get("/api/orgs/" + orgId + "/me/permissions"), token))
        .andExpect(jsonPath("$.role").value("OWNER"))
        .andExpect(jsonPath("$.permissions.length()").value(Permission.values().length))
        .andExpect(jsonPath("$.permissions[0]").value("apikey:manage"));
  }

  @Test
  void shouldRefuseOrgCreation_whenEmailIsNotVerified() throws Exception {
    String email = AuthTestClient.uniqueEmail();
    auth.signUp(email, AuthTestClient.STRONG_PASSWORD, "Unverified")
        .andExpect(status().isAccepted());
    String token =
        auth.loginOk(new AuthTestClient.TestUser(email, AuthTestClient.STRONG_PASSWORD))
            .accessToken();

    mockMvc
        .perform(
            bearer(post("/api/orgs"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Nope\"}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:email-not-verified"));
  }

  @Test
  void shouldRejectMassAssignmentOfOwnerOrId() throws Exception {
    String token = auth.loginOk(auth.registerVerifiedUser()).accessToken();

    mockMvc
        .perform(
            bearer(post("/api/orgs"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\",\"ownerId\":\"" + UUID.randomUUID() + "\"}"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            bearer(post("/api/orgs/" + UUID.randomUUID() + "/projects"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"X\",\"description\":\"\",\"orgId\":\""
                        + UUID.randomUUID()
                        + "\"}"))
        // Body binding precedes the membership check; 400 is the same for every org id.
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldShowViewerOnlyReadPermissions_andListMembersWithRoles() throws Exception {
    String ownerToken = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    AuthTestClient.TestUser viewer = auth.registerVerifiedUser();
    String viewerToken = auth.loginOk(viewer).accessToken();
    UUID orgId = orgs.createOrg(ownerToken, "Readers");
    orgs.addMember(orgId, viewer.email(), "VIEWER");

    String permissions =
        mockMvc
            .perform(bearer(get("/api/orgs/" + orgId + "/me/permissions"), viewerToken))
            .andExpect(jsonPath("$.role").value("VIEWER"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(permissions)
        .contains("org:read", "member:read", "project:read", "task:read")
        .doesNotContain("create", "update", "delete");
    mockMvc
        .perform(bearer(get("/api/orgs/" + orgId + "/members"), viewerToken))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content[1].email").value(viewer.email()))
        .andExpect(jsonPath("$.content[1].role").value("VIEWER"));
  }

  @Test
  void shouldRenameButNeverChangeTheSlug() throws Exception {
    String token = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    UUID orgId = orgs.createOrg(token, "Old");

    mockMvc
        .perform(
            bearer(patch("/api/orgs/" + orgId), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"New\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("New"))
        .andExpect(jsonPath("$.slug").value(org.hamcrest.Matchers.startsWith("old-")));
    assertThat(Arrays.stream(Permission.values()).map(Permission::code)).doesNotHaveDuplicates();
  }
}
