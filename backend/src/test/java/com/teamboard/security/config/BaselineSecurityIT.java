package com.teamboard.security.config;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.common.web.RequestIdFilter;
import com.teamboard.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

class BaselineSecurityIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void shouldExposeHealthPubliclyWithoutComponentDetails() throws Exception {
    mockMvc
        .perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components").doesNotExist());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/actuator/env", "/actuator/beans", "/actuator/configprops"})
  void shouldDenySensitiveActuatorEndpoints_whenAnonymous(String path) throws Exception {
    mockMvc
        .perform(get(path))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void shouldDenySensitiveActuatorEndpoints_evenWhenAuthenticated() throws Exception {
    mockMvc.perform(get("/actuator/env")).andExpect(status().isForbidden());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/", "/api/anything", "/admin", "/index.html"})
  void shouldDenyUnmappedPathsByDefault(String path) throws Exception {
    mockMvc
        .perform(get(path))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"teamboard\""))
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:unauthenticated"))
        .andExpect(jsonPath("$.requestId").exists());
  }

  @Test
  @WithMockUser
  void shouldDenyUnmappedPaths_evenWhenAuthenticated() throws Exception {
    mockMvc
        .perform(get("/admin"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:access-denied"));
  }

  @Test
  void shouldSendSecurityHeadersOnEveryResponse() throws Exception {
    mockMvc
        .perform(get("/actuator/health").secure(true))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("X-Frame-Options", "DENY"))
        .andExpect(header().string("Referrer-Policy", "no-referrer"))
        .andExpect(header().string("Content-Security-Policy", SecurityHeadersPolicy.API_CSP))
        .andExpect(
            header().string("Strict-Transport-Security", "max-age=31536000 ; includeSubDomains"))
        .andExpect(header().string("Permissions-Policy", SecurityHeadersPolicy.PERMISSIONS_POLICY));
  }

  @Test
  void shouldNeverCreateHttpSession() throws Exception {
    mockMvc.perform(get("/api/anything")).andExpect(header().doesNotExist("Set-Cookie"));
  }

  @Test
  void shouldEchoSafeRequestIdAndGenerateOneOtherwise() throws Exception {
    mockMvc
        .perform(get("/actuator/health").header(RequestIdFilter.HEADER, "trace-abc-12345"))
        .andExpect(header().string(RequestIdFilter.HEADER, "trace-abc-12345"));
    mockMvc
        .perform(get("/actuator/health").header(RequestIdFilter.HEADER, "bad\nvalue"))
        .andExpect(header().string(RequestIdFilter.HEADER, matchesPattern("[0-9a-f-]{36}")));
  }

  @Test
  void shouldServeApiDocsReadOnly_whenSpringdocEnabled() throws Exception {
    mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    mockMvc
        .perform(get("/swagger-ui/index.html"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Security-Policy", SecurityHeadersPolicy.API_DOCS_CSP));
    mockMvc.perform(post("/v3/api-docs")).andExpect(status().isUnauthorized());
  }
}
