package com.teamboard.auth.application;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Pads enumeration-sensitive operations to a fixed minimum duration.
 *
 * <p>Signup, login, resend-verification and forgot-password do different amounts of work depending
 * on whether the email belongs to an account (an insert, a token, a lockout update). Even with
 * identical response bodies, that difference is measurable. Waiting until a common deadline removes
 * it, provided the floor exceeds the slowest path (Argon2 hashing dominates). The wait happens
 * outside any transaction, so it never holds a database connection, and with virtual threads it
 * holds no platform thread either.
 */
@Component
public class ResponseTimeEqualizer {

  private final Duration minimum;
  private final TransactionOperations transactions;

  public ResponseTimeEqualizer(AuthProperties properties, TransactionOperations transactions) {
    this.minimum = properties.minimumResponseTime();
    this.transactions = transactions;
  }

  /** Runs {@code work} and returns no earlier than the configured minimum, even if it throws. */
  public void runPadded(Runnable work) {
    Deadline deadline = start();
    try {
      work.run();
    } finally {
      deadline.await();
    }
  }

  /**
   * Like {@link #runPadded}, with {@code work} in its own transaction that ends before the wait.
   */
  public void runPaddedInTransaction(Runnable work) {
    runPadded(() -> transactions.executeWithoutResult(status -> work.run()));
  }

  /** Starts the clock; call {@link Deadline#await()} in a {@code finally} block. */
  public Deadline start() {
    return new Deadline(System.nanoTime() + minimum.toNanos());
  }

  /**
   * The earliest moment the operation may return.
   *
   * @param notBeforeNanos {@link System#nanoTime()} value of the deadline
   */
  public record Deadline(long notBeforeNanos) {

    /** Sleeps until the deadline; returns at once if it has passed or the thread is interrupted. */
    public void await() {
      long remaining = notBeforeNanos - System.nanoTime();
      if (remaining <= 0) {
        return;
      }
      try {
        TimeUnit.NANOSECONDS.sleep(remaining);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
      }
    }
  }
}
