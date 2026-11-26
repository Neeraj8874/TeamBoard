package com.teamboard.auth.api;

import static com.teamboard.support.AuthTestClient.STRONG_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

class LoginIT extends AbstractIntegrationTest {

  private static final Duration MINIMUM_RESPONSE_TIME = Duration.ofMillis(150);

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbc;
  private final ObjectMapper json = new ObjectMapper();
  private AuthTestClient client;

  @BeforeEach
  void setUp() {
    client = new AuthTestClient(mockMvc);
  }

  @Test
  void shouldIssueShortLivedAccessToken_andHardenedRefreshCookie() throws Exception {
    AuthTestClient.TestUser user = client.registerVerifiedUser();

    MockHttpServletResponse response =
        client
            .login(user.email(), user.password())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andExpect(jsonPath("$.refreshToken").doesNotExist())
            .andExpect(header().string("Cache-Control", containsString("no-store")))
            .andReturn()
            .getResponse();

    String cookie = response.getHeader("Set-Cookie");
    assertThat(cookie)
        .startsWith("tb_refresh=")
        .contains("Path=/api/auth/refresh")
        .contains("HttpOnly")
        .contains("SameSite=Strict")
        .contains("Max-Age=604800");
  }

  @Test
  void shouldAnswerIdentically_forUnknownEmailAndWrongPassword() throws Exception {
    AuthTestClient.TestUser user = client.registerVerifiedUser();

    ObjectNode wrongPassword = problemOf(client.login(user.email(), "wrong-password-123"));
    ObjectNode unknownEmail =
        problemOf(client.login(AuthTestClient.uniqueEmail(), "wrong-password-123"));

    assertThat(wrongPassword).isEqualTo(unknownEmail);
    assertThat(wrongPassword.path("status").asInt()).isEqualTo(401);
    assertThat(wrongPassword.path("type").asText())
        .isEqualTo("urn:teamboard:problem:invalid-credentials");
  }

  @Test
  void shouldTakeAtLeastTheMinimumResponseTime_whetherOrNotTheAccountExists() throws Exception {
    AuthTestClient.TestUser user = client.registerVerifiedUser();

    assertThat(timed(() -> client.login(AuthTestClient.uniqueEmail(), "wrong-password-123")))
        .isGreaterThanOrEqualTo(MINIMUM_RESPONSE_TIME);
    assertThat(timed(() -> client.login(user.email(), "wrong-password-123")))
        .isGreaterThanOrEqualTo(MINIMUM_RESPONSE_TIME);
    assertThat(timed(() -> client.signUp(user.email(), STRONG_PASSWORD, "X")))
        .isGreaterThanOrEqualTo(MINIMUM_RESPONSE_TIME);
    assertThat(timed(() -> client.signUp(AuthTestClient.uniqueEmail(), STRONG_PASSWORD, "X")))
        .isGreaterThanOrEqualTo(MINIMUM_RESPONSE_TIME);
  }

  @Test
  void shouldLockAccount_afterFiveFailuresEvenAgainstTheCorrectPassword() throws Exception {
    AuthTestClient.TestUser user = client.registerVerifiedUser();
    for (int attempt = 1; attempt <= 5; attempt++) {
      client
          .login(user.email(), "wrong-password-" + attempt)
          .andExpect(status().isUnauthorized())
          .andExpect(header().exists("RateLimit-Limit"))
          .andExpect(header().exists("RateLimit-Remaining"))
          .andExpect(header().exists("RateLimit-Reset"));
    }

    ObjectNode sixth = problemOf(client.login(user.email(), user.password()));

    assertThat(sixth.path("status").asInt()).isEqualTo(401);
    assertThat(sixth.path("type").asText()).isEqualTo("urn:teamboard:problem:invalid-credentials");
    assertThat(MAILBOX.awaitMessage(user.email(), "temporarily locked").text())
        .contains("unlocks automatically");
  }

  @Test
  void shouldCountParallelGuesses_soConcurrencyCannotBypassTheLockout() throws Exception {
    AuthTestClient.TestUser user = client.registerVerifiedUser();

    try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
      List<Callable<ResultActions>> guesses =
          Collections.nCopies(5, () -> client.login(user.email(), "parallel-guess-wrong"));
      for (Future<ResultActions> guess : pool.invokeAll(guesses)) {
        guess.get().andExpect(status().isUnauthorized());
      }
    }

    client.login(user.email(), user.password()).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRateLimitPerIp_withRetryAfter() throws Exception {
    // 20 per minute, refilled continuously: a few tokens trickle back during the loop.
    MockHttpServletResponse last = null;
    int attempts = 0;
    while (attempts < 30 && (last == null || last.getStatus() != 429)) {
      attempts++;
      last =
          client
              .login("rate-" + attempts + "@example.com", "whatever-password")
              .andReturn()
              .getResponse();
    }

    assertThat(attempts).isBetween(21, 24);
    assertThat(last.getStatus()).isEqualTo(429);
    assertThat(last.getHeader("Retry-After")).matches("\\d+");
    assertThat(last.getHeader("RateLimit-Remaining")).isEqualTo("0");
    assertThat(json.readTree(last.getContentAsString()).path("type").asText())
        .isEqualTo("urn:teamboard:problem:rate-limited");
  }

  @Test
  void shouldRateLimitPerAccount_acrossDifferentIps() throws Exception {
    String target = AuthTestClient.uniqueEmail();
    List<AuthTestClient> clientsOnDifferentIps =
        IntStream.range(0, 11).mapToObj(i -> new AuthTestClient(mockMvc)).toList();
    int lastStatus = 0;
    for (AuthTestClient attacker : clientsOnDifferentIps) {
      lastStatus = attacker.login(target, "guess").andReturn().getResponse().getStatus();
    }

    assertThat(lastStatus).isEqualTo(429);
  }

  @Test
  void shouldUpgradeAWeakerStoredHash_transparentlyOnLogin() throws Exception {
    AuthTestClient.TestUser user = client.registerVerifiedUser();
    Argon2PasswordEncoder legacyParameters = new Argon2PasswordEncoder(16, 32, 1, 4096, 1);
    String legacyHash = "{argon2}" + legacyParameters.encode(user.password());
    jdbc.update("update users set password_hash = ? where email = ?", legacyHash, user.email());

    client.login(user.email(), user.password()).andExpect(status().isOk());

    String upgraded =
        jdbc.queryForObject(
            "select password_hash from users where email = ?", String.class, user.email());
    assertThat(upgraded).isNotEqualTo(legacyHash).contains("m=19456,t=2,p=1");
    client.login(user.email(), user.password()).andExpect(status().isOk());
  }

  @Test
  void shouldRejectOversizedPasswords_beforeHashing() throws Exception {
    client
        .login(AuthTestClient.uniqueEmail(), "x".repeat(10_000))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("password"));
  }

  private ObjectNode problemOf(ResultActions result) throws Exception {
    ObjectNode problem =
        (ObjectNode) json.readTree(result.andReturn().getResponse().getContentAsString());
    problem.remove("requestId");
    problem.remove("timestamp");
    return problem;
  }

  private static Duration timed(ThrowingRunnable action) throws Exception {
    long start = System.nanoTime();
    action.run();
    return Duration.ofNanos(System.nanoTime() - start);
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run() throws Exception;
  }
}
