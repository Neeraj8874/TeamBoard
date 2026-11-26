package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

class ExpiredTokenPurgeJobIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private ExpiredTokenPurgeJob job;

  @Test
  void shouldDeleteOnlyExpiredTokens() throws Exception {
    AuthTestClient client = new AuthTestClient(mockMvc);
    AuthTestClient.TestUser user = client.registerVerifiedUser();
    client.loginOk(user);
    client.loginOk(user);
    String userId =
        jdbc.queryForObject(
            "select id::text from users where email = ?", String.class, user.email());
    jdbc.update(
        "update refresh_tokens set expires_at = now() - interval '1 minute' where id ="
            + " (select id from refresh_tokens where user_id = ?::uuid limit 1)",
        userId);

    job.purgeExpiredTokens();

    Integer remaining =
        jdbc.queryForObject(
            "select count(*) from refresh_tokens where user_id = ?::uuid", Integer.class, userId);
    Integer expired =
        jdbc.queryForObject(
            "select count(*) from refresh_tokens where expires_at < now()", Integer.class);
    assertThat(remaining).isOne();
    assertThat(expired).isZero();
  }
}
