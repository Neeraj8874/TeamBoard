package com.teamboard.auth.api;

import static com.teamboard.support.AuthTestClient.ALLOWED_ORIGIN;
import static com.teamboard.support.AuthTestClient.REFRESH_COOKIE;
import static com.teamboard.support.AuthTestClient.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

class RefreshTokenIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbc;
  private AuthTestClient client;
  private AuthTestClient.Tokens login;

  @BeforeEach
  void setUp() throws Exception {
    client = new AuthTestClient(mockMvc);
    login = client.loginOk(client.registerVerifiedUser());
  }

  @Test
  void shouldRotate_issuingNewTokensInTheSameSession() throws Exception {
    AuthTestClient.Tokens rotated =
        client.tokensOf(client.refresh(login.refreshToken()).andExpect(status().isOk()));

    assertThat(rotated.refreshToken()).isNotEqualTo(login.refreshToken());
    assertThat(rotated.accessToken()).isNotEqualTo(login.accessToken());
    mockMvc.perform(bearer(get("/api/users/me"), rotated.accessToken())).andExpect(status().isOk());
    mockMvc
        .perform(bearer(get("/api/sessions"), rotated.accessToken()))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  @Test
  void shouldRevokeTheWholeFamily_whenARotatedTokenIsReused() throws Exception {
    AuthTestClient.Tokens legitimate =
        client.tokensOf(client.refresh(login.refreshToken()).andExpect(status().isOk()));

    client
        .refresh(login.refreshToken())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:invalid-refresh-token"));

    client.refresh(legitimate.refreshToken()).andExpect(status().isUnauthorized());
    mockMvc
        .perform(bearer(get("/api/users/me"), legitimate.accessToken()))
        .andExpect(status().isUnauthorized());
    Integer liveTokens =
        jdbc.queryForObject(
            "select count(*) from refresh_tokens where family_id ="
                + " (select family_id from refresh_tokens where token_hash = encode(sha256(?::bytea), 'hex'))"
                + " and revoked_at is null",
            Integer.class,
            login.refreshToken());
    assertThat(liveTokens).isZero();
  }

  @Test
  void shouldRejectRefresh_withoutCsrfToken() throws Exception {
    mockMvc
        .perform(
            client
                .withIp(post("/api/auth/refresh"))
                .header("Origin", ALLOWED_ORIGIN)
                .cookie(new Cookie(REFRESH_COOKIE, login.refreshToken())))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:csrf-rejected"));
  }

  @Test
  void shouldRejectRefresh_whenCsrfHeaderDoesNotMatchCookie() throws Exception {
    AuthTestClient.Csrf csrf = client.csrf();

    mockMvc
        .perform(
            client
                .withIp(post("/api/auth/refresh"))
                .header("Origin", ALLOWED_ORIGIN)
                .header("X-XSRF-TOKEN", "forged")
                .cookie(csrf.cookie(), new Cookie(REFRESH_COOKIE, login.refreshToken())))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldRejectRefresh_withoutAnOriginEvenWithAValidCsrfToken() throws Exception {
    AuthTestClient.Csrf csrf = client.csrf();

    mockMvc
        .perform(
            client
                .withIp(post("/api/auth/refresh"))
                .header("X-XSRF-TOKEN", csrf.headerValue())
                .cookie(csrf.cookie(), new Cookie(REFRESH_COOKIE, login.refreshToken())))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:csrf-rejected"));
    client.refresh(login.refreshToken()).andExpect(status().isOk());
  }

  @Test
  void shouldRejectRefresh_fromAForeignOriginEvenWithAValidCsrfToken() throws Exception {
    AuthTestClient.Csrf csrf = client.csrf();

    // Rejected by the CORS filter, which runs before the origin check.
    mockMvc
        .perform(
            client
                .withIp(post("/api/auth/refresh"))
                .header("Origin", "https://evil.example")
                .header("X-XSRF-TOKEN", csrf.headerValue())
                .cookie(csrf.cookie(), new Cookie(REFRESH_COOKIE, login.refreshToken())))
        .andExpect(status().isForbidden());
    client.refresh(login.refreshToken()).andExpect(status().isOk());
  }

  @Test
  void shouldHandOutAHardenedCsrfCookie() throws Exception {
    Cookie cookie =
        mockMvc
            .perform(client.withIp(get("/api/auth/csrf")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
            .andReturn()
            .getResponse()
            .getCookie(AuthTestClient.CSRF_COOKIE);

    assertThat(cookie.isHttpOnly()).isTrue();
    assertThat(cookie.getSecure()).isTrue();
    assertThat(cookie.getPath()).isEqualTo("/api/auth");
    assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
  }

  @Test
  void shouldReject_whenRefreshCookieIsMissingOrUnknown() throws Exception {
    AuthTestClient.Csrf csrf = client.csrf();
    mockMvc
        .perform(
            client
                .withIp(post("/api/auth/refresh"))
                .header("Origin", ALLOWED_ORIGIN)
                .header("X-XSRF-TOKEN", csrf.headerValue())
                .cookie(csrf.cookie()))
        .andExpect(status().isUnauthorized());

    client.refresh("unknown-token").andExpect(status().isUnauthorized());
  }

  @Test
  void shouldDenyUnlistedPathsUnderTheAuthChain() throws Exception {
    mockMvc.perform(client.withIp(get("/api/auth/login"))).andExpect(status().isUnauthorized());
    mockMvc
        .perform(client.withIp(post("/api/auth/admin")).header("Origin", ALLOWED_ORIGIN))
        .andExpect(status().isUnauthorized());
  }
}
