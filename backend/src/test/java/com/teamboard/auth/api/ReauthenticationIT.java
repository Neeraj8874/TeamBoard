package com.teamboard.auth.api;

import static com.teamboard.support.Problems.problemType;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Sudo mode must not turn a stolen access token into a password oracle. */
class ReauthenticationIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private AuthTestClient auth;
  private OrgTestClient orgs;

  @BeforeEach
  void setUp() {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
  }

  @Test
  void shouldCountWrongPasswordsTowardsTheAccountLockout() throws Exception {
    AuthTestClient.TestUser user = auth.registerVerifiedUser();
    String token = auth.loginOk(user).accessToken();

    for (int attempt = 1; attempt <= 5; attempt++) {
      reauthenticate(token, "wrong-password-" + attempt)
          .andExpect(status().isForbidden())
          .andExpect(problemType("reauthentication-failed"));
    }

    auth.login(user.email(), user.password()).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRateLimitPerAccount() throws Exception {
    AuthTestClient.TestUser user = auth.registerVerifiedUser();
    String token = auth.loginOk(user).accessToken();
    for (int attempt = 1; attempt <= 5; attempt++) {
      reauthenticate(token, user.password()).andExpect(status().isNoContent());
    }

    reauthenticate(token, user.password())
        .andExpect(status().isTooManyRequests())
        .andExpect(header().exists("Retry-After"));
  }

  @Test
  void shouldRequireAnAccessToken_andABoundedPassword() throws Exception {
    auth.postJson("/api/sessions/current/reauthenticate", Map.of("password", "whatever"))
        .andExpect(status().isUnauthorized());
    String token = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    reauthenticate(token, "x".repeat(10_000)).andExpect(status().isBadRequest());
  }

  private ResultActions reauthenticate(String token, String password) throws Exception {
    return orgs.call(
        token,
        HttpMethod.POST,
        "/api/sessions/current/reauthenticate",
        Map.of("password", password));
  }
}
