package com.teamboard.auth.api;

import static com.teamboard.support.AuthTestClient.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class SessionsIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private final ObjectMapper json = new ObjectMapper();
  private AuthTestClient client;
  private AuthTestClient.TestUser user;

  @BeforeEach
  void setUp() throws Exception {
    client = new AuthTestClient(mockMvc);
    user = client.registerVerifiedUser();
  }

  @Test
  void shouldListActiveSessions_flaggingTheCurrentOne() throws Exception {
    AuthTestClient.Tokens laptop = client.loginOk(user);
    client.loginOk(user);

    JsonNode page = sessions(laptop.accessToken());

    assertThat(page.path("totalElements").asInt()).isEqualTo(2);
    assertThat(page.path("content").findValuesAsText("current"))
        .containsExactlyInAnyOrder("true", "false");
    assertThat(page.path("content").get(0).path("ipAddress").asText()).isEqualTo(client.clientIp());
  }

  @Test
  void shouldRevokeAnotherSession_killingItsAccessAndRefreshTokens() throws Exception {
    AuthTestClient.Tokens laptop = client.loginOk(user);
    AuthTestClient.Tokens phone = client.loginOk(user);
    String phoneSession = otherSessionId(laptop.accessToken());

    mockMvc
        .perform(bearer(delete("/api/sessions/" + phoneSession), laptop.accessToken()))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(bearer(get("/api/users/me"), phone.accessToken()))
        .andExpect(status().isUnauthorized());
    client.refresh(phone.refreshToken()).andExpect(status().isUnauthorized());
    mockMvc.perform(bearer(get("/api/users/me"), laptop.accessToken())).andExpect(status().isOk());
  }

  @Test
  void shouldAnswer404_forAnotherUsersSessionOrAnUnknownOne() throws Exception {
    AuthTestClient.Tokens mine = client.loginOk(user);
    AuthTestClient.Tokens victim = client.loginOk(client.registerVerifiedUser());
    String victimSession = currentSessionId(victim.accessToken());

    mockMvc
        .perform(bearer(delete("/api/sessions/" + victimSession), mine.accessToken()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:session-not-found"));
    mockMvc
        .perform(bearer(delete("/api/sessions/" + UUID.randomUUID()), mine.accessToken()))
        .andExpect(status().isNotFound());
    mockMvc.perform(bearer(get("/api/users/me"), victim.accessToken())).andExpect(status().isOk());
  }

  @Test
  void shouldLogOut_revokingTheStillUnexpiredAccessTokenAndClearingTheCookie() throws Exception {
    AuthTestClient.Tokens tokens = client.loginOk(user);

    mockMvc
        .perform(bearer(delete("/api/sessions/current"), tokens.accessToken()))
        .andExpect(status().isNoContent())
        .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

    mockMvc
        .perform(bearer(get("/api/users/me"), tokens.accessToken()))
        .andExpect(status().isUnauthorized());
    client.refresh(tokens.refreshToken()).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldLogOutEverywhere() throws Exception {
    AuthTestClient.Tokens first = client.loginOk(user);
    AuthTestClient.Tokens second = client.loginOk(user);

    mockMvc
        .perform(bearer(delete("/api/sessions"), first.accessToken()))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(bearer(get("/api/users/me"), first.accessToken()))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(bearer(get("/api/users/me"), second.accessToken()))
        .andExpect(status().isUnauthorized());
    client.refresh(second.refreshToken()).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRequireAuthentication_forEverySessionEndpoint() throws Exception {
    mockMvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
    mockMvc.perform(delete("/api/sessions")).andExpect(status().isUnauthorized());
    mockMvc.perform(delete("/api/sessions/current")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(delete("/api/sessions/" + UUID.randomUUID()))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldCapPageSize() throws Exception {
    AuthTestClient.Tokens tokens = client.loginOk(user);

    mockMvc
        .perform(bearer(get("/api/sessions?size=100000"), tokens.accessToken()))
        .andExpect(jsonPath("$.size").value(100));
  }

  private JsonNode sessions(String accessToken) throws Exception {
    return json.readTree(
        mockMvc
            .perform(bearer(get("/api/sessions"), accessToken))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  private String currentSessionId(String accessToken) throws Exception {
    for (JsonNode session : sessions(accessToken).path("content")) {
      if (session.path("current").asBoolean()) {
        return session.path("id").asText();
      }
    }
    throw new AssertionError("no current session");
  }

  private String otherSessionId(String accessToken) throws Exception {
    for (JsonNode session : sessions(accessToken).path("content")) {
      if (!session.path("current").asBoolean()) {
        return session.path("id").asText();
      }
    }
    throw new AssertionError("no other session");
  }
}
