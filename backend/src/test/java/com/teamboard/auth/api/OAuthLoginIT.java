package com.teamboard.auth.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.FakeOAuthProvider.GitHubUser;
import com.teamboard.support.FakeOAuthProvider.GoogleUser;
import com.teamboard.support.OAuthTestClient;
import com.teamboard.support.OAuthTestClient.Authorization;
import com.teamboard.support.OAuthTestClient.Landing;
import com.teamboard.support.OrgTestClient;
import com.teamboard.support.TotpCodes;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** OAuth sign-in: PKCE, browser binding, the one-time SPA handoff, and account creation. */
class OAuthLoginIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private AuthTestClient auth;
  private OAuthTestClient oauth;
  private JdbcTemplate db;

  @BeforeEach
  void setUp() {
    auth = new AuthTestClient(mockMvc);
    oauth = new OAuthTestClient(mockMvc, auth);
    db = new OrgTestClient(mockMvc).ownerJdbc();
  }

  @Test
  void shouldListTheConfiguredProviders_withoutAuthentication() throws Exception {
    mockMvc
        .perform(get("/api/auth/oauth/providers"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.providers").value(contains("github", "google")));
  }

  @Test
  void shouldUsePkceStateAndNonce_bindingTheRequestToTheBrowser() throws Exception {
    Authorization authorization = oauth.start("google");
    Map<String, String> params = authorization.parameters();

    assertThat(params)
        .containsEntry("response_type", "code")
        .containsEntry("code_challenge_method", "S256")
        .containsKeys("state", "nonce", "code_challenge", "redirect_uri");
    Cookie binding = authorization.requestCookie();
    assertThat(binding.isHttpOnly()).isTrue();
    assertThat(binding.getAttribute("SameSite")).isEqualTo("Lax");
    assertThat(binding.getPath()).isEqualTo("/login/oauth2/code");

    String code = OAUTH_PROVIDER.grantGoogle(newGoogleUser(true), authorization.nonce());
    oauth.callback("google", code, authorization.state(), binding);

    String verifier = OAUTH_PROVIDER.codeVerifierFor(code).orElseThrow();
    assertThat(s256(verifier)).isEqualTo(params.get("code_challenge"));
  }

  @Test
  void shouldCreateAVerifiedAccountWithoutPassword_forANewGoogleUser() throws Exception {
    GoogleUser user = newGoogleUser(true);
    Landing landing = oauth.signInWithGoogle(OAUTH_PROVIDER, user);

    assertThat(landing.location()).startsWith("http://localhost:5173/oauth/callback?code=");
    assertThat(landing.location()).doesNotContain("eyJ");
    Cookie handoff = landing.handoffCookie().orElseThrow();
    assertThat(handoff.isHttpOnly()).isTrue();
    assertThat(handoff.getAttribute("SameSite")).isEqualTo("Strict");
    assertThat(handoff.getPath()).isEqualTo("/api/auth/oauth/exchange");

    String accessToken =
        auth.tokensOf(
                oauth
                    .exchange(landing)
                    .andExpect(status().isOk())
                    .andExpect(cookie().exists(AuthTestClient.REFRESH_COOKIE))
                    .andExpect(cookie().maxAge(OAuthTestClient.HANDOFF_COOKIE, 0)))
            .accessToken();
    me(accessToken)
        .andExpect(jsonPath("$.email").value(user.email()))
        .andExpect(jsonPath("$.emailVerified").value(true))
        .andExpect(jsonPath("$.hasPassword").value(false));
  }

  @Test
  void shouldAcceptTheCodeOnlyOnce() throws Exception {
    Landing landing = oauth.signInWithGoogle(OAUTH_PROVIDER, newGoogleUser(true));

    oauth.exchange(landing).andExpect(status().isOk());

    oauth
        .exchange(landing)
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-oauth-code"));
  }

  @Test
  void shouldBurnACodePresentedWithoutItsBrowserCookie() throws Exception {
    Landing landing = oauth.signInWithGoogle(OAUTH_PROVIDER, newGoogleUser(true));

    oauth
        .exchange(landing.code(), new Cookie(OAuthTestClient.HANDOFF_COOKIE, "forged"))
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-oauth-code"));

    oauth.exchange(landing).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRequireOriginAndCsrfToken_forTheExchange() throws Exception {
    Landing landing = oauth.signInWithGoogle(OAUTH_PROVIDER, newGoogleUser(true));

    mockMvc
        .perform(
            auth.withIp(post("/api/auth/oauth/exchange"))
                .header("Origin", AuthTestClient.ALLOWED_ORIGIN)
                .cookie(landing.handoffCookie().orElseThrow())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + landing.code() + "\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldRefuseACallbackWithoutTheRequestCookie_loginCsrf() throws Exception {
    Authorization authorization = oauth.start("google");
    String code = OAUTH_PROVIDER.grantGoogle(newGoogleUser(true), authorization.nonce());

    Landing landing = oauth.callback("google", code, authorization.state(), null);

    assertThat(landing.query()).containsEntry("error", "oauth-failed").doesNotContainKey("code");
    assertThat(landing.handoffCookie()).isEmpty();
  }

  @Test
  void shouldRefuseAReplayedCallback() throws Exception {
    Authorization authorization = oauth.start("google");
    String code = OAUTH_PROVIDER.grantGoogle(newGoogleUser(true), authorization.nonce());
    Cookie binding = authorization.requestCookie();
    oauth.callback("google", code, authorization.state(), binding);

    Landing replay = oauth.callback("google", code, authorization.state(), binding);

    assertThat(replay.query()).containsEntry("error", "oauth-failed");
  }

  @Test
  void shouldNeverCreateAnAccount_fromAnUnverifiedEmail() throws Exception {
    GoogleUser unverified = newGoogleUser(false);
    GitHubUser noVerifiedPrimary =
        new GitHubUser(
            42_000_001L,
            "octo-unverified",
            null,
            List.of(Map.of("email", uniqueEmail(), "primary", true, "verified", false)));

    assertThat(oauth.signInWithGoogle(OAUTH_PROVIDER, unverified).query())
        .containsEntry("error", "oauth-email-not-verified");
    assertThat(oauth.signInWithGitHub(OAUTH_PROVIDER, noVerifiedPrimary).query())
        .containsEntry("error", "oauth-email-not-verified");
    assertThat(accountsWithEmail(unverified.email())).isZero();
  }

  @Test
  void shouldUseGitHubsNumericId_andItsVerifiedPrimaryEmail() throws Exception {
    String primary = uniqueEmail();
    long githubId = Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000L);
    GitHubUser user =
        new GitHubUser(
            githubId,
            "octocat",
            "Octo Cat",
            List.of(
                Map.of("email", uniqueEmail(), "primary", false, "verified", true),
                Map.of("email", primary, "primary", true, "verified", true)));

    String accessToken =
        auth.tokensOf(oauth.exchange(oauth.signInWithGitHub(OAUTH_PROVIDER, user))).accessToken();

    me(accessToken).andExpect(jsonPath("$.email").value(primary));
    assertThat(
            db.queryForObject(
                "select provider_user_id from oauth_accounts where provider = 'github' and email = ?",
                String.class,
                primary))
        .isEqualTo(Long.toString(githubId));
  }

  @Test
  void shouldSignAnMfaAccountInOnlyAfterItsSecondFactor() throws Exception {
    GoogleUser user = newGoogleUser(true);
    String token =
        auth.tokensOf(oauth.exchange(oauth.signInWithGoogle(OAUTH_PROVIDER, user))).accessToken();
    String secret =
        new ObjectMapper()
            .readTree(
                mockMvc
                    .perform(AuthTestClient.bearer(post("/api/users/me/mfa/enrollment"), token))
                    .andReturn()
                    .getResponse()
                    .getContentAsString())
            .path("secret")
            .asText();
    mockMvc
        .perform(
            AuthTestClient.bearer(post("/api/users/me/mfa/enrollment/confirm"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + TotpCodes.now(secret) + "\"}"))
        .andExpect(status().isOk());

    oauth
        .exchange(oauth.signInWithGoogle(OAUTH_PROVIDER, user))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mfaToken").isNotEmpty())
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(cookie().doesNotExist(AuthTestClient.REFRESH_COOKIE));
  }

  private ResultActions me(String accessToken) throws Exception {
    return mockMvc
        .perform(AuthTestClient.bearer(get("/api/users/me"), accessToken))
        .andExpect(status().isOk());
  }

  private int accountsWithEmail(String email) {
    return db.queryForObject("select count(*) from users where email = ?", Integer.class, email);
  }

  static GoogleUser newGoogleUser(boolean verified) {
    return new GoogleUser(UUID.randomUUID().toString(), uniqueEmail(), verified, "Gina Google");
  }

  static String uniqueEmail() {
    return AuthTestClient.uniqueEmail();
  }

  private static String s256(String verifier) throws Exception {
    byte[] digest =
        MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }
}
