package com.teamboard.auth.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.AuthTestClient.TestUser;
import com.teamboard.support.MailpitClient;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Changing the password and the email address of the signed-in account. */
class AccountSecurityIT extends AbstractIntegrationTest {

  private static final String NEW_PASSWORD = "copper-lantern-meadow-58";

  @Autowired private MockMvc mockMvc;
  @Autowired private StringRedisTemplate redis;
  private final ObjectMapper json = new ObjectMapper();
  private AuthTestClient auth;
  private TestUser user;
  private String token;

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    user = auth.registerVerifiedUser();
    token = auth.loginOk(user).accessToken();
  }

  @Test
  void shouldChangeThePassword_keepingOnlyThisSession() throws Exception {
    String otherSession = auth.loginOk(user).accessToken();

    changePassword(token, NEW_PASSWORD).andExpect(status().isNoContent());

    auth.login(user.email(), user.password()).andExpect(status().isUnauthorized());
    auth.login(user.email(), NEW_PASSWORD).andExpect(status().isOk());
    call(token, get("/api/users/me")).andExpect(status().isOk());
    call(otherSession, get("/api/users/me")).andExpect(status().isUnauthorized());
    MAILBOX.awaitMessage(user.email(), "password was changed");
  }

  @Test
  void shouldInvalidateAnOutstandingResetLink_whenThePasswordChanges() throws Exception {
    auth.postJson("/api/auth/password/forgot", Map.of("email", user.email()))
        .andExpect(status().isAccepted());
    String resetToken =
        MailpitClient.tokenIn(MAILBOX.awaitMessage(user.email(), "Reset your TeamBoard password"));

    changePassword(token, NEW_PASSWORD).andExpect(status().isNoContent());

    auth.postJson(
            "/api/auth/password/reset", Map.of("token", resetToken, "password", "attacker-pw-9921"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldApplyThePasswordPolicy_andRequireSudoMode() throws Exception {
    changePassword(token, "short").andExpect(status().isBadRequest());

    forgetRecentAuthentication();
    changePassword(token, NEW_PASSWORD)
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
  }

  @Test
  void shouldMoveTheAccount_onlyAfterTheNewAddressIsConfirmed() throws Exception {
    String newEmail = AuthTestClient.uniqueEmail();

    requestEmailChange(token, newEmail).andExpect(status().isAccepted());
    call(token, get("/api/users/me")).andExpect(jsonPath("$.email").value(user.email()));

    String link = MailpitClient.tokenIn(MAILBOX.awaitMessage(newEmail, "Confirm your new"));
    confirm(link).andExpect(status().isNoContent());

    call(token, get("/api/users/me"))
        .andExpect(jsonPath("$.email").value(newEmail))
        .andExpect(jsonPath("$.emailVerified").value(true));
    auth.login(newEmail, user.password()).andExpect(status().isOk());
    auth.login(user.email(), user.password()).andExpect(status().isUnauthorized());
    MailpitClient.Mail notice = MAILBOX.awaitMessage(user.email(), "email address was changed");
    assertThat(notice.text()).contains(newEmail.charAt(0) + "***@example.com");
    confirm(link).andExpect(status().isBadRequest());
  }

  @Test
  void shouldInvalidateLinksSentToTheOldAddress() throws Exception {
    auth.postJson("/api/auth/password/forgot", Map.of("email", user.email()));
    String oldResetLink =
        MailpitClient.tokenIn(MAILBOX.awaitMessage(user.email(), "Reset your TeamBoard password"));
    String newEmail = AuthTestClient.uniqueEmail();
    requestEmailChange(token, newEmail);
    confirm(MailpitClient.tokenIn(MAILBOX.awaitMessage(newEmail, "Confirm your new")))
        .andExpect(status().isNoContent());

    auth.postJson(
            "/api/auth/password/reset",
            Map.of("token", oldResetLink, "password", "attacker-pw-9921"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldAnswerTheSame_forAnAddressThatIsAlreadyTaken() throws Exception {
    TestUser other = auth.registerVerifiedUser();

    requestEmailChange(token, other.email()).andExpect(status().isAccepted());

    MAILBOX.awaitMessage(other.email(), "Someone tried to use your email");
    assertThat(MAILBOX.messagesTo(other.email()))
        .noneMatch(mail -> mail.subject().contains("Confirm your new"));
    call(token, get("/api/users/me")).andExpect(jsonPath("$.email").value(user.email()));
  }

  @Test
  void shouldRefuseTheCurrentAddress_andRequireSudoMode() throws Exception {
    requestEmailChange(token, user.email().toUpperCase(Locale.ROOT))
        .andExpect(status().isBadRequest())
        .andExpect(problemType("email-unchanged"));

    forgetRecentAuthentication();
    requestEmailChange(token, AuthTestClient.uniqueEmail())
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
  }

  private ResultActions changePassword(String accessToken, String newPassword) throws Exception {
    return call(accessToken, put("/api/users/me/password"), Map.of("newPassword", newPassword));
  }

  private ResultActions requestEmailChange(String accessToken, String newEmail) throws Exception {
    return call(accessToken, post("/api/users/me/email-change"), Map.of("newEmail", newEmail));
  }

  private ResultActions confirm(String linkToken) throws Exception {
    return auth.postJson("/api/auth/email-change/confirm", Map.of("token", linkToken));
  }

  private ResultActions call(String accessToken, MockHttpServletRequestBuilder request)
      throws Exception {
    return mockMvc.perform(AuthTestClient.bearer(request, accessToken));
  }

  private ResultActions call(
      String accessToken, MockHttpServletRequestBuilder request, Map<String, String> body)
      throws Exception {
    return mockMvc.perform(
        AuthTestClient.bearer(request, accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body)));
  }

  private void forgetRecentAuthentication() throws Exception {
    redis.delete("tb:recent-auth:" + AuthTestClient.sessionIdOf(token));
  }
}
