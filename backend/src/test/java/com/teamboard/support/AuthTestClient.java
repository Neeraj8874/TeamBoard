package com.teamboard.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Drives the auth API like the SPA does. Each instance uses its own client IP, so per-IP rate
 * limits of one test never affect another.
 */
public final class AuthTestClient {

  public static final String ALLOWED_ORIGIN = "http://localhost:5173";
  public static final String REFRESH_COOKIE = "tb_refresh";
  public static final String CSRF_COOKIE = "XSRF-TOKEN";
  public static final String STRONG_PASSWORD = "violet-tram-orbit-91";

  private final MockMvc mockMvc;
  private final ObjectMapper json = new ObjectMapper();
  private final String clientIp = randomIp();

  public AuthTestClient(MockMvc mockMvc) {
    this.mockMvc = mockMvc;
  }

  /** A registered, verified user. */
  public record TestUser(String email, String password) {}

  /** Access token plus refresh cookie from a login or refresh. */
  public record Tokens(String accessToken, String refreshToken) {}

  /** A CSRF token pair: the cookie value and the header value from the body. */
  public record Csrf(Cookie cookie, String headerValue) {}

  public static String uniqueEmail() {
    return "user-" + UUID.randomUUID() + "@example.com";
  }

  public static String randomIp() {
    ThreadLocalRandom random = ThreadLocalRandom.current();
    return "10." + random.nextInt(256) + "." + random.nextInt(256) + "." + random.nextInt(1, 255);
  }

  public String clientIp() {
    return clientIp;
  }

  /** Signs up, follows the emailed link and returns the credentials. */
  public TestUser registerVerifiedUser() throws Exception {
    String email = uniqueEmail();
    signUp(email, STRONG_PASSWORD, "Test User").andExpect(status().isAccepted());
    String token =
        MailpitClient.tokenIn(
            AbstractIntegrationTest.MAILBOX.awaitMessage(email, "Verify your TeamBoard"));
    postJson("/api/auth/verify-email", Map.of("token", token)).andExpect(status().isNoContent());
    return new TestUser(email, STRONG_PASSWORD);
  }

  public ResultActions signUp(String email, String password, String name) throws Exception {
    return postJson("/api/auth/signup", Map.of("email", email, "password", password, "name", name));
  }

  public ResultActions login(String email, String password) throws Exception {
    return postJson("/api/auth/login", Map.of("email", email, "password", password));
  }

  /** Logs in and returns the issued tokens; fails the test unless the login succeeds. */
  public Tokens loginOk(TestUser user) throws Exception {
    return tokensOf(login(user.email(), user.password()).andExpect(status().isOk()));
  }

  public Csrf csrf() throws Exception {
    MockHttpServletResponse response =
        mockMvc.perform(withIp(get("/api/auth/csrf"))).andReturn().getResponse();
    String header = json.readTree(response.getContentAsString()).path("token").asText();
    return new Csrf(response.getCookie(CSRF_COOKIE), header);
  }

  /** A browser-like refresh: allowed Origin, CSRF cookie + header, refresh cookie. */
  public ResultActions refresh(String refreshToken) throws Exception {
    Csrf csrf = csrf();
    return mockMvc.perform(
        withIp(post("/api/auth/refresh"))
            .header("Origin", ALLOWED_ORIGIN)
            .header("X-XSRF-TOKEN", csrf.headerValue())
            .cookie(csrf.cookie(), new Cookie(REFRESH_COOKIE, refreshToken)));
  }

  public Tokens tokensOf(ResultActions result) throws Exception {
    MockHttpServletResponse response = result.andReturn().getResponse();
    JsonNode body = json.readTree(response.getContentAsString());
    Cookie refresh = response.getCookie(REFRESH_COOKIE);
    return new Tokens(
        body.path("accessToken").asText(), refresh == null ? null : refresh.getValue());
  }

  public ResultActions postJson(String path, Object body) throws Exception {
    return mockMvc.perform(
        withIp(post(path))
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body)));
  }

  public MockHttpServletRequestBuilder withIp(MockHttpServletRequestBuilder request) {
    return request.with(servletRequest -> {
      servletRequest.setRemoteAddr(clientIp);
      return servletRequest;
    });
  }

  /** The {@code sid} claim of an access token (read without verification: test-only). */
  public static UUID sessionIdOf(String accessToken) throws Exception {
    String payload = accessToken.split("\\.")[1];
    JsonNode claims = new ObjectMapper().readTree(Base64.getUrlDecoder().decode(payload));
    return UUID.fromString(claims.path("sid").asText());
  }

  public static MockHttpServletRequestBuilder bearer(
      MockHttpServletRequestBuilder request, String accessToken) {
    return request.header("Authorization", "Bearer " + accessToken);
  }
}
