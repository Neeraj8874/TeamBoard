package com.teamboard.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.teamboard.support.AbstractIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The frontend's API types are generated from {@code frontend/openapi/openapi.json}. This test
 * fails when that snapshot no longer matches the backend, so the SPA can never silently drift from
 * the API. Refresh it with {@code ./gradlew integrationTest --tests '*OpenApiContractIT'
 * -Dteamboard.openapi.update=true}, then {@code npm run gen:api} in {@code frontend/}.
 */
class OpenApiContractIT extends AbstractIntegrationTest {

  static final Path SNAPSHOT = Path.of("..", "frontend", "openapi", "openapi.json");

  @Autowired private MockMvc mockMvc;

  @Test
  void shouldMatchTheSnapshotTheFrontendIsGeneratedFrom() throws Exception {
    String current = canonical(fetchSpec());

    if (Boolean.getBoolean("teamboard.openapi.update")) {
      Files.writeString(SNAPSHOT, current, StandardCharsets.UTF_8);
    }

    assertThat(Files.exists(SNAPSHOT)).as("snapshot %s exists", SNAPSHOT).isTrue();
    assertThat(Files.readString(SNAPSHOT, StandardCharsets.UTF_8))
        .as("frontend/openapi/openapi.json is stale; regenerate it (see class Javadoc)")
        .isEqualTo(current);
  }

  private String fetchSpec() throws Exception {
    return mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString(StandardCharsets.UTF_8);
  }

  /** Sorted keys and a server URL independent of the test port, so the snapshot is stable. */
  private static String canonical(String spec) throws Exception {
    ObjectMapper mapper =
        new ObjectMapper()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .enable(SerializationFeature.INDENT_OUTPUT);
    JsonNode tree = mapper.readTree(spec);
    ((com.fasterxml.jackson.databind.node.ObjectNode) tree).remove("servers");
    Object sorted = mapper.treeToValue(tree, Object.class);
    return mapper.writeValueAsString(sorted) + "\n";
  }
}
