package com.teamboard.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
  private static final LockoutPolicy POLICY = new LockoutPolicy(5, Duration.ofMinutes(15));

  private final User user =
      User.register(
          UUID.randomUUID(), new EmailAddress("a@example.com"), "Alice", "{argon2}hash", NOW);

  @Test
  void shouldStartUnverifiedAndUnlocked() {
    assertThat(user.isEmailVerified()).isFalse();
    assertThat(user.isLockedAt(NOW)).isFalse();
    assertThat(user.failedLoginCount()).isZero();
  }

  @Test
  void shouldCountFailures_belowTheThreshold() {
    User afterFour = failTimes(user, 4);

    assertThat(afterFour.failedLoginCount()).isEqualTo(4);
    assertThat(afterFour.isLockedAt(NOW)).isFalse();
  }

  @Test
  void shouldLockForFifteenMinutes_onTheFifthFailure() {
    User locked = failTimes(user, 5);

    assertThat(locked.isLockedAt(NOW)).isTrue();
    assertThat(locked.isLockedAt(NOW.plus(Duration.ofMinutes(15)).minusSeconds(1))).isTrue();
    assertThat(locked.isLockedAt(NOW.plus(Duration.ofMinutes(15)))).isFalse();
    assertThat(locked.failedLoginCount()).isZero();
  }

  @Test
  void shouldClearFailures_onSuccessfulLogin() {
    User cleared = failTimes(user, 3).recordSuccessfulLogin();

    assertThat(cleared.failedLoginCount()).isZero();
    assertThat(cleared.lockedUntil()).isEmpty();
  }

  @Test
  void shouldLiftLockout_whenPasswordChanges() {
    User reset = failTimes(user, 5).changePassword("{argon2}new");

    assertThat(reset.isLockedAt(NOW)).isFalse();
    assertThat(reset.passwordHash()).contains("{argon2}new");
  }

  @Test
  void shouldKeepFirstVerificationTime_whenVerifiedTwice() {
    User verified = user.verifyEmail(NOW).verifyEmail(NOW.plusSeconds(60));

    assertThat(verified.emailVerifiedAt()).contains(NOW);
  }

  @Test
  void shouldNeverRenderThePasswordHash() {
    assertThat(user.toString()).doesNotContain("argon2");
  }

  private static User failTimes(User start, int times) {
    User current = start;
    for (int i = 0; i < times; i++) {
      current = current.recordFailedLogin(NOW, POLICY);
    }
    return current;
  }
}
