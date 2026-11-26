package com.teamboard.security.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.common.api.ProblemDetailFactory;
import com.teamboard.common.api.ProblemDetailResponseWriter;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

class ProblemDetailSecurityHandlersTest {

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final ProblemDetailFactory problems = new ProblemDetailFactory(Clock.systemUTC());
  private final ProblemDetailResponseWriter writer = new ProblemDetailResponseWriter(objectMapper);

  @Test
  void shouldReturn401ProblemWithBearerChallenge_whenUnauthenticated() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    new ProblemDetailAuthenticationEntryPoint(problems, writer)
        .commence(
            new MockHttpServletRequest(),
            response,
            new BadCredentialsException("signature mismatch for kid=k1"));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(MediaType.parseMediaType(response.getContentType()))
        .isEqualTo(MediaType.parseMediaType("application/problem+json;charset=UTF-8"));
    assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
    JsonNode body = objectMapper.readTree(response.getContentAsString());
    assertThat(body.get("type").asText()).isEqualTo("urn:teamboard:problem:unauthenticated");
    assertThat(response.getContentAsString()).doesNotContain("signature mismatch");
  }

  @Test
  void shouldReturn403ProblemWithoutNamingThePermission_whenAccessDenied() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    new ProblemDetailAccessDeniedHandler(problems, writer)
        .handle(
            new MockHttpServletRequest(),
            response,
            new AccessDeniedException("missing task:delete"));

    assertThat(response.getStatus()).isEqualTo(403);
    JsonNode body = objectMapper.readTree(response.getContentAsString());
    assertThat(body.get("type").asText()).isEqualTo("urn:teamboard:problem:access-denied");
    assertThat(response.getContentAsString()).doesNotContain("task:delete");
  }

  @Test
  void shouldTellClientsToFetchACsrfToken_whenCsrfOrOriginIsRejected() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    new ProblemDetailAccessDeniedHandler(problems, writer)
        .handle(new MockHttpServletRequest(), response, new UntrustedOriginException());

    assertThat(response.getStatus()).isEqualTo(403);
    JsonNode body = objectMapper.readTree(response.getContentAsString());
    assertThat(body.get("type").asText()).isEqualTo("urn:teamboard:problem:csrf-rejected");
  }
}
