package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.support.PropertyFixtures;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

class ResponseTimeEqualizerTest {

  private static final Duration FLOOR = Duration.ofMillis(120);

  private final ResponseTimeEqualizer equalizer =
      new ResponseTimeEqualizer(
          PropertyFixtures.auth(PropertyFixtures.refreshToken(true), FLOOR),
          TransactionOperations.withoutTransaction());

  @Test
  void shouldPadFastWork_toTheConfiguredFloor() {
    long start = System.nanoTime();

    equalizer.runPadded(() -> {});

    assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(FLOOR);
  }

  @Test
  void shouldPad_evenWhenTheWorkFails() {
    long start = System.nanoTime();

    assertThatThrownBy(() ->
            equalizer.runPaddedInTransaction(() -> {
              throw new IllegalStateException("boom");
            }))
        .isInstanceOf(IllegalStateException.class);

    assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(FLOOR);
  }

  @Test
  void shouldNotWait_whenDeadlineHasPassed() {
    ResponseTimeEqualizer.Deadline past = new ResponseTimeEqualizer.Deadline(System.nanoTime() - 1);
    long start = System.nanoTime();

    past.await();

    assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(FLOOR);
  }

  @Test
  void shouldStopWaiting_andKeepInterruptFlagWhenInterrupted() {
    Thread.currentThread().interrupt();

    equalizer.start().await();

    assertThat(Thread.interrupted()).isTrue();
  }
}
