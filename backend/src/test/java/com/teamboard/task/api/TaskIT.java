package com.teamboard.task.api;

import static com.teamboard.support.AuthTestClient.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class TaskIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private OrgTestClient orgs;
  private String owner;
  private String member;
  private UUID memberId;
  private UUID orgId;
  private UUID projectId;

  @BeforeEach
  void setUp() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    owner = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    AuthTestClient.TestUser memberUser = auth.registerVerifiedUser();
    member = auth.loginOk(memberUser).accessToken();
    orgId = orgs.createOrg(owner, "Board");
    orgs.addMember(orgId, memberUser.email(), "MEMBER");
    memberId =
        UUID.fromString(
            orgs.ownerJdbc()
                .queryForObject(
                    "select id::text from users where email = ?",
                    String.class,
                    memberUser.email()));
    projectId = orgs.createProject(owner, orgId);
  }

  @Test
  void shouldRejectAStaleVersion_withConflict() throws Exception {
    UUID taskId = orgs.createTask(owner, orgId, projectId);
    update(owner, taskId, "First", 0)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(1));

    update(owner, taskId, "Lost update", 0)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:task-version-conflict"));
  }

  @Test
  void shouldLetAMemberMoveATaskAssignedToThem_butNotDeleteIt() throws Exception {
    UUID taskId = orgs.createTask(owner, orgId, projectId);
    mockMvc
        .perform(
            bearer(put("/api/orgs/" + orgId + "/tasks/" + taskId), owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("Assigned", "TODO", memberId, 0)))
        .andExpect(status().isOk());

    update(member, taskId, "In progress by assignee", 1).andExpect(status().isOk());
    mockMvc
        .perform(bearer(delete("/api/orgs/" + orgId + "/tasks/" + taskId), member))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldFilterTasksByStatus_andCascadeOnProjectDeletion() throws Exception {
    UUID done = orgs.createTask(owner, orgId, projectId);
    orgs.createTask(owner, orgId, projectId);
    update(owner, done, "Started", 0).andExpect(status().isOk());

    mockMvc
        .perform(
            bearer(
                get("/api/orgs/" + orgId + "/projects/" + projectId + "/tasks?status=IN_PROGRESS"),
                owner))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value(done.toString()));
    mockMvc
        .perform(bearer(delete("/api/orgs/" + orgId + "/projects/" + projectId), owner))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(bearer(get("/api/orgs/" + orgId + "/tasks/" + done), owner))
        .andExpect(status().isNotFound());
  }

  @Test
  void shouldRejectMassAssignmentOfCreatorOrProject() throws Exception {
    UUID taskId = orgs.createTask(member, orgId, projectId);

    mockMvc
        .perform(
            bearer(put("/api/orgs/" + orgId + "/tasks/" + taskId), member)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"title\":\"x\",\"description\":\"\",\"status\":\"TODO\",\"version\":0,"
                        + "\"createdBy\":\""
                        + UUID.randomUUID()
                        + "\"}"))
        .andExpect(status().isBadRequest());
  }

  private org.springframework.test.web.servlet.ResultActions update(
      String token, UUID taskId, String title, long version) throws Exception {
    return mockMvc.perform(
        bearer(put("/api/orgs/" + orgId + "/tasks/" + taskId), token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body(title, "IN_PROGRESS", null, version)));
  }

  private static String body(String title, String status, UUID assignee, long version) {
    String assigneeJson = assignee == null ? "null" : "\"" + assignee + "\"";
    return "{\"title\":\""
        + title
        + "\",\"description\":\"\",\"status\":\""
        + status
        + "\",\"assigneeId\":"
        + assigneeJson
        + ",\"version\":"
        + version
        + "}";
  }
}
