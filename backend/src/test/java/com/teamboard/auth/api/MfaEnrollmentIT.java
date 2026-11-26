package com.teamboard.auth.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.MfaTestClient;
import com.teamboard.support.MfaTestClient.Enrolled;
import com.teamboard.support.OrgTestClient;
import com.teamboard.support.TotpCodes;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Enrolling, managing and disabling the second factor; secrets at rest; sudo mode. */
class MfaEnrollmentIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private StringRedisTemplate redis;
  private AuthTestClient auth;
  private MfaTestClient mfa;
  private JdbcTemplate db;

  @BeforeEach
  void setUp() {
    auth = new AuthTestClient(mockMvc);
    db = new OrgTestClient(mockMvc).ownerJdbc();
    mfa = new MfaTestClient(mockMvc, auth, db);
  }

  @Test
  void shouldEnableMfaOnlyWithAValidCode_andShowTenBackupCodes() throws Exception {
    String token = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    ResultActions started = mfa.startEnrollment(token).andExpect(status().isOk());
    String secret = mfa.body(started).path("secret").asText();

    assertThat(secret).matches("^[A-Z2-7]{32}$");
    assertThat(mfa.body(started).path("otpauthUri").asText())
        .startsWith("otpauth://totp/TeamBoard:")
        .contains("secret=" + secret, "issuer=TeamBoard", "digits=6", "period=30");
    mfa.confirm(token, "123456".equals(TotpCodes.now(secret)) ? "654321" : "123456")
        .andExpect(status().isBadRequest())
        .andExpect(problemType("invalid-mfa-code"));

    mfa.confirm(token, TotpCodes.now(secret))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.backupCodes.length()").value(10));
    call(token, get("/api/users/me")).andExpect(jsonPath("$.mfaEnabled").value(true));
    call(token, get("/api/users/me/mfa"))
        .andExpect(jsonPath("$.enabled").value(true))
        .andExpect(jsonPath("$.backupCodesRemaining").value(10));
  }

  @Test
  void shouldStoreTheSecretEncrypted_andOnlyHashesOfBackupCodes() throws Exception {
    Enrolled enrolled = mfa.enrolledUser();

    String stored =
        db.queryForObject(
            "select mfa_secret from users where email = ?", String.class, enrolled.user().email());
    assertThat(stored).startsWith("v1:").doesNotContain(enrolled.secret());
    List<String> hashes =
        db.queryForList(
            "select c.code_hash from mfa_backup_codes c join users u on u.id = c.user_id"
                + " where u.email = ?",
            String.class,
            enrolled.user().email());
    String normalised = enrolled.backupCodes().get(0).replace("-", "");
    assertThat(hashes).hasSize(10).contains(TokenHashing.sha256Hex(normalised));
    assertThat(hashes).noneMatch(hash -> hash.contains(normalised));
  }

  @Test
  void shouldEndOtherSessions_whenMfaIsEnabled() throws Exception {
    AuthTestClient.TestUser user = auth.registerVerifiedUser();
    String current = auth.loginOk(user).accessToken();
    String other = auth.loginOk(user).accessToken();
    String secret = mfa.body(mfa.startEnrollment(current)).path("secret").asText();

    mfa.confirm(current, TotpCodes.now(secret)).andExpect(status().isOk());

    call(other, get("/api/users/me")).andExpect(status().isUnauthorized());
    call(current, get("/api/users/me")).andExpect(status().isOk());
  }

  @Test
  void shouldRequireSudoMode_forEveryChange() throws Exception {
    Enrolled enrolled = mfa.enrolledUser();
    forgetRecentAuthentication(enrolled.accessToken());

    mfa.startEnrollment(enrolled.accessToken())
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-required"));
    call(enrolled.accessToken(), delete("/api/users/me/mfa"))
        .andExpect(problemType("reauthentication-required"));
    call(enrolled.accessToken(), post("/api/users/me/mfa/backup-codes"))
        .andExpect(problemType("reauthentication-required"));
  }

  @Test
  void shouldRequireTheCodeToReauthenticate_thenDisableWithANotice() throws Exception {
    Enrolled enrolled = mfa.enrolledUser();
    String token = enrolled.accessToken();
    forgetRecentAuthentication(token);

    reauthenticate(token, Map.of("password", enrolled.user().password()))
        .andExpect(status().isForbidden())
        .andExpect(problemType("reauthentication-failed"));
    reauthenticate(
            token,
            Map.of(
                "password", enrolled.user().password(), "code", TotpCodes.next(enrolled.secret())))
        .andExpect(status().isNoContent());

    call(token, delete("/api/users/me/mfa")).andExpect(status().isNoContent());

    MAILBOX.awaitMessage(enrolled.user().email(), "Two-factor authentication was turned off");
    auth.login(enrolled.user().email(), enrolled.user().password())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
    assertThat(
            db.queryForObject(
                "select count(*) from mfa_backup_codes c join users u on u.id = c.user_id"
                    + " where u.email = ?",
                Integer.class,
                enrolled.user().email()))
        .isZero();
  }

  @Test
  void shouldInvalidateOldBackupCodes_whenRegenerated() throws Exception {
    Enrolled enrolled = mfa.enrolledUser();

    ResultActions regenerated =
        call(enrolled.accessToken(), post("/api/users/me/mfa/backup-codes"))
            .andExpect(status().isOk());
    String fresh = mfa.body(regenerated).path("backupCodes").get(0).asText();

    mfa.verify(mfa.mfaTokenFor(enrolled.user()), enrolled.backupCodes().get(0))
        .andExpect(status().isUnauthorized());
    mfa.verify(mfa.mfaTokenFor(enrolled.user()), fresh).andExpect(status().isOk());
  }

  @Test
  void shouldRefuseConfirmingWithoutEnrollment_andEnrollingTwice() throws Exception {
    String token = auth.loginOk(auth.registerVerifiedUser()).accessToken();

    mfa.confirm(token, "123456")
        .andExpect(status().isConflict())
        .andExpect(problemType("mfa-enrollment-not-started"));

    Enrolled enrolled = mfa.enrolledUser();
    mfa.startEnrollment(enrolled.accessToken())
        .andExpect(status().isConflict())
        .andExpect(problemType("mfa-already-enabled"));
  }

  private ResultActions call(String token, MockHttpServletRequestBuilder request) throws Exception {
    return mockMvc.perform(AuthTestClient.bearer(request, token));
  }

  private ResultActions reauthenticate(String token, Map<String, String> body) throws Exception {
    return mockMvc.perform(
        AuthTestClient.bearer(post("/api/sessions/current/reauthenticate"), token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(new ObjectMapper().writeValueAsString(body)));
  }

  private void forgetRecentAuthentication(String token) throws Exception {
    redis.delete("tb:recent-auth:" + AuthTestClient.sessionIdOf(token));
  }
}
