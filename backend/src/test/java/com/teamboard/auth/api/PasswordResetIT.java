package com.teamboard.auth.api;

import static com.teamboard.support.AuthTestClient.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.MailpitClient;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class PasswordResetIT extends AbstractIntegrationTest {

  private static final String NEW_PASSWORD = "amber-quilt-harbor-77";

  @Autowired private MockMvc mockMvc;
  private AuthTestClient client;
  private AuthTestClient.TestUser user;

  @BeforeEach
  void setUp() throws Exception {
    client = new AuthTestClient(mockMvc);
    user = client.registerVerifiedUser();
  }

  @Test
  void shouldResetPassword_andEndEverySession() throws Exception {
    AuthTestClient.Tokens oldSession = client.loginOk(user);

    String token = requestResetToken();
    client
        .postJson("/api/auth/password/reset", Map.of("token", token, "newPassword", NEW_PASSWORD))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(bearer(get("/api/users/me"), oldSession.accessToken()))
        .andExpect(status().isUnauthorized());
    client.refresh(oldSession.refreshToken()).andExpect(status().isUnauthorized());
    client.login(user.email(), user.password()).andExpect(status().isUnauthorized());
    client.login(user.email(), NEW_PASSWORD).andExpect(status().isOk());
    assertThat(MAILBOX.awaitMessage(user.email(), "password was changed").text())
        .contains("signed out");
  }

  @Test
  void shouldAcceptTheLinkOnlyOnce() throws Exception {
    String token = requestResetToken();
    client
        .postJson("/api/auth/password/reset", Map.of("token", token, "newPassword", NEW_PASSWORD))
        .andExpect(status().isNoContent());

    client
        .postJson(
            "/api/auth/password/reset",
            Map.of("token", token, "newPassword", "other-" + NEW_PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:invalid-token"));
  }

  @Test
  void shouldKeepTheLinkUsable_whenTheNewPasswordIsRejected() throws Exception {
    String token = requestResetToken();

    client
        .postJson("/api/auth/password/reset", Map.of("token", token, "newPassword", "qwerty123456"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:weak-password"));
    client
        .postJson("/api/auth/password/reset", Map.of("token", token, "newPassword", NEW_PASSWORD))
        .andExpect(status().isNoContent());
  }

  @Test
  void shouldUnlockALockedAccount() throws Exception {
    for (int attempt = 1; attempt <= 5; attempt++) {
      client.login(user.email(), "wrong-password-" + attempt);
    }
    client.login(user.email(), user.password()).andExpect(status().isUnauthorized());

    String token = requestResetToken();
    client
        .postJson("/api/auth/password/reset", Map.of("token", token, "newPassword", NEW_PASSWORD))
        .andExpect(status().isNoContent());

    client.login(user.email(), NEW_PASSWORD).andExpect(status().isOk());
  }

  @Test
  void shouldAnswerIdentically_forUnknownEmailsAndSendNothing() throws Exception {
    String unknown = AuthTestClient.uniqueEmail();

    String body =
        client
            .postJson("/api/auth/password/forgot", Map.of("email", unknown))
            .andExpect(status().isAccepted())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body).isEmpty();
    requestResetToken();
    assertThat(MAILBOX.messagesTo(unknown)).isEmpty();
  }

  @Test
  void shouldNotAcceptAVerificationLinkAsAResetLink() throws Exception {
    String email = AuthTestClient.uniqueEmail();
    client.signUp(email, AuthTestClient.STRONG_PASSWORD, "A");
    String verifyToken =
        MailpitClient.tokenIn(MAILBOX.awaitMessage(email, "Verify your TeamBoard"));

    client
        .postJson(
            "/api/auth/password/reset", Map.of("token", verifyToken, "newPassword", NEW_PASSWORD))
        .andExpect(status().isBadRequest());
  }

  private String requestResetToken() throws Exception {
    int before = MAILBOX.messagesTo(user.email()).size();
    client
        .postJson("/api/auth/password/forgot", Map.of("email", user.email()))
        .andExpect(status().isAccepted());
    return MailpitClient.tokenIn(
        MAILBOX.awaitMessagesTo(user.email(), before + 1).stream()
            .filter(mail -> mail.subject().contains("Reset your TeamBoard password"))
            .findFirst()
            .orElseThrow());
  }
}
