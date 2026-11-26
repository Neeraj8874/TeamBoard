package com.teamboard.auth.application;

import static com.teamboard.support.BeanValidation.violationsOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.auth.application.AuthProperties.RefreshToken;
import com.teamboard.support.PropertyFixtures;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AuthPropertiesTest {

  @Test
  void shouldAcceptSpecDefaults() {
    AuthProperties properties = PropertyFixtures.auth();

    assertThat(violationsOf(properties)).isEmpty();
    assertThat(properties.lockoutPolicy().maxFailedAttempts()).isEqualTo(5);
    assertThat(properties.lockoutPolicy().lockDuration()).isEqualTo(Duration.ofMinutes(15));
  }

  @Test
  void shouldReject_whenRefreshTtlExceedsThirtyDays() {
    AuthProperties properties =
        PropertyFixtures.auth(
            new RefreshToken(Duration.ofDays(31), Duration.ofDays(60), "tb_refresh", true));

    assertThat(violationsOf(properties)).anyMatch(v -> v.startsWith("refreshToken.ttl"));
  }

  @Test
  void shouldReject_whenSessionCapIsShorterThanTokenTtl() {
    AuthProperties properties =
        PropertyFixtures.auth(
            new RefreshToken(Duration.ofDays(7), Duration.ofDays(1), "tb_refresh", true));

    assertThat(violationsOf(properties))
        .anyMatch(v -> v.startsWith("refreshToken.sessionCapAtLeastTokenTtl"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"bad name", "a;Path=/", "tb=refresh"})
  void shouldReject_whenCookieNameCouldInjectAttributes(String cookieName) {
    AuthProperties properties =
        PropertyFixtures.auth(
            new RefreshToken(Duration.ofDays(7), Duration.ofDays(30), cookieName, true));

    assertThat(violationsOf(properties)).anyMatch(v -> v.startsWith("refreshToken.cookieName"));
  }

  @Test
  void shouldReject_whenPasswordMinimumIsBelowTwelve() {
    AuthProperties defaults = PropertyFixtures.auth();
    AuthProperties weak =
        new AuthProperties(
            defaults.refreshToken(),
            new AuthProperties.Password(8),
            defaults.lockout(),
            defaults.emailLinks(),
            defaults.minimumResponseTime(),
            defaults.purgeCron());

    assertThat(violationsOf(weak)).anyMatch(v -> v.startsWith("password.minLength"));
  }

  @Test
  void shouldReject_whenResetLinksLiveLongerThanTwoHours() {
    AuthProperties defaults = PropertyFixtures.auth();
    AuthProperties longLived =
        new AuthProperties(
            defaults.refreshToken(),
            defaults.password(),
            defaults.lockout(),
            new AuthProperties.EmailLinks(
                Duration.ofHours(24), Duration.ofDays(1), Duration.ofHours(1)),
            defaults.minimumResponseTime(),
            defaults.purgeCron());

    assertThat(violationsOf(longLived)).anyMatch(v -> v.startsWith("emailLinks.passwordResetTtl"));
  }

  @Test
  void shouldCapRefreshExpiryAtSessionLifetime() {
    Instant sessionStart = Instant.parse("2026-01-01T00:00:00Z");
    Instant nearTheEnd = sessionStart.plus(Duration.ofDays(28));

    Instant expiry = PropertyFixtures.auth().sessionLifetime().expiryFor(sessionStart, nearTheEnd);

    assertThat(expiry).isEqualTo(sessionStart.plus(Duration.ofDays(30)));
  }
}
