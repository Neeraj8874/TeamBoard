package com.teamboard.auth.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.FakeOAuthProvider.GoogleUser;
import com.teamboard.support.OAuthTestClient;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Explicit account linking (never silent) and managing linked provider accounts. */
class OAuthAccountLinkingIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private StringRedisTemplate redis;
  private final ObjectMapper json = new ObjectMapper();
  private AuthTestClient auth;
  private OAuthTestClient oauth;

  @BeforeEach
  void setUp() {
    auth = new AuthTestClient(mockMvc);
    oauth = new OAuthTestClient(mockMvc, auth);
  }

  @Test
  void shouldAskForThePasswordInsteadOfSigningIn_whenTheEmailHasAnAccount() throws Exception {
    AuthTestClient.TestUser existing = auth.registerVerifiedUser();

    oauth
        .exchange(oauth.signInWithGoogle(OAUTH_PROVIDER, googleUserFor(existing.email())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.linkToken").isNotEmpty())
        .andExpect(jsonPath("$.provider").value("google"))
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(cookie().doesNotExist(AuthTestClient.REFRESH_COOKIE));
  }

  @Test
  void shouldLinkOnlyWithTheRightPassword_onceAndWithANotice() throws Exception {
    AuthTestClient.TestUser existing = auth.registerVerifiedUser();
    GoogleUser google = googleUserFor(existing.email());
    String linkToken = linkTokenFor(google);

    link(linkToken, "wrong-password-123")
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-credentials"));
    link(linkToken, existing.password())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
    link(linkToken, existing.password())
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-link-token"));

    MAILBOX.awaitMessage(existing.email(), "new sign-in method was added");
    oauth
        .exchange(oauth.signInWithGoogle(OAUTH_PROVIDER, google))
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  @Test
  void shouldRefuseASecondAccountOfTheSameProvider() throws Exception {
    AuthTestClient.TestUser existing = auth.registerVerifiedUser();
    link(linkTokenFor(googleUserFor(existing.email())), existing.password())
        .andExpect(status().isOk());

    String secondGoogleAccount = linkTokenFor(googleUserFor(existing.email()));

    link(secondGoogleAccount, existing.password())
        .andExpect(status().isConflict())
        .andExpect(problemType("oauth-account-already-linked"));
  }

  @Test
  void shouldCountWrongLinkPasswordsTowardsTheLockout() throws Exception {
    AuthTestClient.TestUser existing = auth.registerVerifiedUser();
    String linkToken = linkTokenFor(googleUserFor(existing.email()));

    for (int attempt = 0; attempt < 5; attempt++) {
      link(linkToken, "wrong-password-" + attempt).andExpect(status().isUnauthorized());
    }

    // Locked: even the right password fails, through any door. (The link endpoint itself is
    // also rate limited per account at the same threshold, so it answers 429 by now.)
    auth.login(existing.email(), existing.password()).andExpect(status().isUnauthorized());
    link(linkToken, existing.password()).andExpect(status().isTooManyRequests());
  }

  @Test
  void shouldNeverUnlinkTheLastWayToSignIn() throws Exception {
    String token = oauthOnlyAccount();

    unlink(token, "google")
        .andExpect(status().isConflict())
        .andExpect(problemType("last-sign-in-method"));

    mockMvc
        .perform(
            AuthTestClient.bearer(put("/api/users/me/password"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("newPassword", "a-brand-new-pass-77"))))
        .andExpect(status().isNoContent());
    unlink(token, "google").andExpect(status().isNoContent());
    accounts(token).andExpect(jsonPath("$").isEmpty());
  }

  @Test
  void shouldListLinks_andAnswer404ForAProviderNotLinked() throws Exception {
    String token = oauthOnlyAccount();

    accounts(token)
        .andExpect(jsonPath("$[0].provider").value("google"))
        .andExpect(jsonPath("$[0].linkedAt").isNotEmpty());
    unlink(token, "github")
        .andExpect(status().isNotFound())
        .andExpect(problemType("oauth-account-not-found"));
  }

  @Test
  void shouldRequireSudoMode_toUnlink() throws Exception {
    String token = oauthOnlyAccount();
    redisForget(token);

    unlink(token, "google")
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
  }

  private String oauthOnlyAccount() throws Exception {
    GoogleUser user = googleUserFor(AuthTestClient.uniqueEmail());
    return auth.tokensOf(oauth.exchange(oauth.signInWithGoogle(OAUTH_PROVIDER, user)))
        .accessToken();
  }

  private String linkTokenFor(GoogleUser google) throws Exception {
    String body =
        oauth
            .exchange(oauth.signInWithGoogle(OAUTH_PROVIDER, google))
            .andReturn()
            .getResponse()
            .getContentAsString();
    return json.readTree(body).path("linkToken").asText();
  }

  private ResultActions link(String linkToken, String password) throws Exception {
    return auth.postJson(
        "/api/auth/oauth/link", Map.of("linkToken", linkToken, "password", password));
  }

  private ResultActions unlink(String token, String provider) throws Exception {
    return mockMvc.perform(
        AuthTestClient.bearer(delete("/api/users/me/oauth-accounts/" + provider), token));
  }

  private ResultActions accounts(String token) throws Exception {
    return mockMvc
        .perform(AuthTestClient.bearer(get("/api/users/me/oauth-accounts"), token))
        .andExpect(status().isOk());
  }

  private void redisForget(String token) throws Exception {
    assertThat(redis.delete("tb:recent-auth:" + AuthTestClient.sessionIdOf(token))).isTrue();
  }

  private static GoogleUser googleUserFor(String email) {
    return new GoogleUser(UUID.randomUUID().toString(), email, true, "Linked User");
  }
}
