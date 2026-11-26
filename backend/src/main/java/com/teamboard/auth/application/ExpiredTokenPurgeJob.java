package com.teamboard.auth.application;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes refresh and verification tokens past their expiry. An expired token can never be used
 * again, and dropping its row also drops the IP address and user agent it recorded (data
 * minimisation). Idempotent, so running it on several instances at once is harmless.
 */
@Component
public class ExpiredTokenPurgeJob {

  private static final Logger LOG = LoggerFactory.getLogger(ExpiredTokenPurgeJob.class);

  private final RefreshTokenStore refreshTokens;
  private final VerificationTokenStore verificationTokens;
  private final Clock clock;

  public ExpiredTokenPurgeJob(
      RefreshTokenStore refreshTokens, VerificationTokenStore verificationTokens, Clock clock) {
    this.refreshTokens = refreshTokens;
    this.verificationTokens = verificationTokens;
    this.clock = clock;
  }

  /** Runs on {@code teamboard.auth.purge-cron}. */
  @Scheduled(cron = "${teamboard.auth.purge-cron}")
  @Transactional
  public void purgeExpiredTokens() {
    Instant now = clock.instant();
    int refresh = refreshTokens.deleteExpiredBefore(now);
    int verification = verificationTokens.deleteExpiredBefore(now);
    LOG.info(
        "Purged {} expired refresh tokens and {} expired verification tokens",
        refresh,
        verification);
  }
}
