package com.teamboard.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Enrolls test users in MFA through the real API and drives the two-step sign-in. */
public final class MfaTestClient {

  private final MockMvc mockMvc;
  private final AuthTestClient auth;
  private final JdbcTemplate ownerJdbc;
  private final ObjectMapper json = new ObjectMapper();

  public MfaTestClient(MockMvc mockMvc, AuthTestClient auth, JdbcTemplate ownerJdbc) {
    this.mockMvc = mockMvc;
    this.auth = auth;
    this.ownerJdbc = ownerJdbc;
  }

  /** A user with MFA on: their session token (from before), TOTP secret and backup codes. */
  public record Enrolled(
      AuthTestClient.TestUser user, String accessToken, String secret, List<String> backupCodes) {}

  /** Registers a user, enrolls them and confirms with the current code. */
  public Enrolled enrolledUser() throws Exception {
    AuthTestClient.TestUser user = auth.registerVerifiedUser();
    String token = auth.loginOk(user).accessToken();
    String secret = body(startEnrollment(token).andExpect(status().isOk())).path("secret").asText();
    JsonNode codes = body(confirm(token, TotpCodes.now(secret)).andExpect(status().isOk()));
    List<String> backupCodes = new ArrayList<>();
    codes.path("backupCodes").forEach(code -> backupCodes.add(code.asText()));
    return new Enrolled(user, token, secret, backupCodes);
  }

  public ResultActions startEnrollment(String token) throws Exception {
    return mockMvc.perform(AuthTestClient.bearer(post("/api/users/me/mfa/enrollment"), token));
  }

  public ResultActions confirm(String token, String code) throws Exception {
    return mockMvc.perform(
        AuthTestClient.bearer(post("/api/users/me/mfa/enrollment/confirm"), token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("code", code))));
  }

  /** Password step; returns the {@code mfa_pending} token. */
  public String mfaTokenFor(AuthTestClient.TestUser user) throws Exception {
    return body(auth.login(user.email(), user.password()).andExpect(status().isOk()))
        .path("mfaToken")
        .asText();
  }

  public ResultActions verify(String mfaToken, String code) throws Exception {
    return auth.postJson("/api/auth/mfa/verify", Map.of("mfaToken", mfaToken, "code", code));
  }

  /**
   * Test back door: forgets the last used TOTP step, so a test can use the current code again
   * without waiting 30 seconds. Replay protection itself is tested without it.
   */
  public void allowTotpReuse(String email) {
    ownerJdbc.update("update users set mfa_last_used_step = null where email = ?", email);
  }

  public JsonNode body(ResultActions result) throws Exception {
    return json.readTree(result.andReturn().getResponse().getContentAsString());
  }
}
