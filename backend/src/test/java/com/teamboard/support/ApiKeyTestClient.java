package com.teamboard.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Creates API keys through the API and calls endpoints with them. */
public final class ApiKeyTestClient {

  public static final String HEADER = "X-API-Key";

  private final MockMvc mockMvc;
  private final ObjectMapper json = new ObjectMapper();

  public ApiKeyTestClient(MockMvc mockMvc) {
    this.mockMvc = mockMvc;
  }

  /** {@code POST /api/orgs/{orgId}/api-keys} as the holder of {@code accessToken}. */
  public ResultActions createRequest(String accessToken, UUID orgId, List<String> scopes)
      throws Exception {
    return mockMvc.perform(
        AuthTestClient.bearer(post("/api/orgs/" + orgId + "/api-keys"), accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("name", "test key", "scopes", scopes))));
  }

  /** Creates a key (the caller must be in sudo mode); returns the whole response body. */
  public JsonNode create(String accessToken, UUID orgId, List<String> scopes) throws Exception {
    String body =
        createRequest(accessToken, orgId, scopes)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(body);
  }

  /** Creates a key and returns its secret value. */
  public String createKey(String accessToken, UUID orgId, List<String> scopes) throws Exception {
    return create(accessToken, orgId, scopes).path("key").asText();
  }

  public ResultActions call(String key, HttpMethod method, String path) throws Exception {
    return mockMvc.perform(request(method, path).header(HEADER, key));
  }

  public ResultActions postJson(String key, String path, Object body) throws Exception {
    return mockMvc.perform(
        post(path)
            .header(HEADER, key)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body)));
  }
}
