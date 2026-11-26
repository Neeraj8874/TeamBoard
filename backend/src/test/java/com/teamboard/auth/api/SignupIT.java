package com.teamboard.auth.api;

import static com.teamboard.support.AuthTestClient.STRONG_PASSWORD;
import static com.teamboard.support.AuthTestClient.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.MailpitClient;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

class SignupIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbc;
  private AuthTestClient client;

  @BeforeEach
  void setUp() {
    client = new AuthTestClient(mockMvc);
  }

  @Test
  void shouldSignUpVerifyAndLogIn_withUnverifiedLoginAllowed() throws Exception {
    String email = AuthTestClient.uniqueEmail();

    client.signUp(email, STRONG_PASSWORD, "Ada").andExpect(status().isAccepted());
    AuthTestClient.Tokens beforeVerification =
        client.loginOk(new AuthTestClient.TestUser(email, STRONG_PASSWORD));
    mockMvc
        .perform(bearer(get("/api/users/me"), beforeVerification.accessToken()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.emailVerified").value(false));

    String token = MailpitClient.tokenIn(MAILBOX.awaitMessage(email, "Verify your TeamBoard"));
    client
        .postJson("/api/auth/verify-email", Map.of("token", token))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(bearer(get("/api/users/me"), beforeVerification.accessToken()))
        .andExpect(jsonPath("$.email").value(email))
        .andExpect(jsonPath("$.name").value("Ada"))
        .andExpect(jsonPath("$.emailVerified").value(true));
  }

  @Test
  void shouldStoreOnlyAnArgon2Hash_andOnlyATokenHash() throws Exception {
    String email = AuthTestClient.uniqueEmail();

    client.signUp(email, STRONG_PASSWORD, "Ada").andExpect(status().isAccepted());
    String token = MailpitClient.tokenIn(MAILBOX.awaitMessage(email, "Verify your TeamBoard"));

    String hash =
        jdbc.queryForObject("select password_hash from users where email = ?", String.class, email);
    assertThat(hash).startsWith("{argon2}$argon2id$").doesNotContain(STRONG_PASSWORD);
    Integer rawTokenRows =
        jdbc.queryForObject(
            "select count(*) from verification_tokens where token_hash = ?", Integer.class, token);
    assertThat(rawTokenRows).isZero();
  }

  @Test
  void shouldAnswerIdentically_andNotifyTheOwnerWhenEmailIsAlreadyRegistered() throws Exception {
    AuthTestClient.TestUser existing = client.registerVerifiedUser();

    String body =
        client
            .signUp(existing.email().toUpperCase(Locale.ROOT), STRONG_PASSWORD, "Mallory")
            .andExpect(status().isAccepted())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body).isEmpty();
    assertThat(MAILBOX.awaitMessage(existing.email(), "tried to create").text())
        .contains("no new account was created");
    Integer accounts =
        jdbc.queryForObject(
            "select count(*) from users where email = ?", Integer.class, existing.email());
    assertThat(accounts).isOne();
  }

  @Test
  void shouldRejectMassAssignment_ofRoleOrSuperAdminFields() throws Exception {
    client
        .postJson(
            "/api/auth/signup",
            Map.of(
                "email",
                AuthTestClient.uniqueEmail(),
                "password",
                STRONG_PASSWORD,
                "name",
                "Eve",
                "isSuperAdmin",
                true,
                "role",
                "OWNER"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectCommonAndShortPasswords_withAnActionableReason() throws Exception {
    client
        .signUp(AuthTestClient.uniqueEmail(), "qwerty123456", "Eve")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:weak-password"));
    client
        .signUp(AuthTestClient.uniqueEmail(), "short", "Eve")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("The password must be at least 12 characters long."));
  }

  @Test
  void shouldRejectVerificationLinks_thatWereAlreadyUsedOrNeverExisted() throws Exception {
    String email = AuthTestClient.uniqueEmail();
    client.signUp(email, STRONG_PASSWORD, "Ada").andExpect(status().isAccepted());
    String token = MailpitClient.tokenIn(MAILBOX.awaitMessage(email, "Verify your TeamBoard"));

    client
        .postJson("/api/auth/verify-email", Map.of("token", token))
        .andExpect(status().isNoContent());
    client
        .postJson("/api/auth/verify-email", Map.of("token", token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:invalid-token"));
    client
        .postJson("/api/auth/verify-email", Map.of("token", "made-up"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldResendOnlyToUnverifiedAccounts_withoutRevealingWhich() throws Exception {
    String unverified = AuthTestClient.uniqueEmail();
    client.signUp(unverified, STRONG_PASSWORD, "Ada").andExpect(status().isAccepted());
    MAILBOX.awaitMessage(unverified, "Verify your TeamBoard");

    client
        .postJson("/api/auth/verify-email/resend", Map.of("email", unverified))
        .andExpect(status().isAccepted());
    client
        .postJson("/api/auth/verify-email/resend", Map.of("email", AuthTestClient.uniqueEmail()))
        .andExpect(status().isAccepted());

    assertThat(MAILBOX.awaitMessagesTo(unverified, 2)).hasSize(2);
  }

  @Test
  void shouldSupersedeTheFirstLink_whenANewOneIsSent() throws Exception {
    String email = AuthTestClient.uniqueEmail();
    client.signUp(email, STRONG_PASSWORD, "Ada").andExpect(status().isAccepted());
    String first = MailpitClient.tokenIn(MAILBOX.awaitMessage(email, "Verify your TeamBoard"));
    client.postJson("/api/auth/verify-email/resend", Map.of("email", email));
    MAILBOX.awaitMessagesTo(email, 2);

    client
        .postJson("/api/auth/verify-email", Map.of("token", first))
        .andExpect(status().isBadRequest());
  }
}
