package com.teamboard.auth.application;

import com.teamboard.auth.domain.SessionLifetime;
import com.teamboard.user.domain.LockoutPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Session and credential-lifecycle settings for the auth feature. Bounds are enforced at startup so
 * no deployment can configure, say, a one-character password minimum or a year-long reset link.
 *
 * @param refreshToken refresh-token lifetime and cookie settings
 * @param password password policy settings
 * @param lockout account lockout after repeated failures
 * @param emailLinks lifetimes of emailed single-use links
 * @param minimumResponseTime floor applied to login, signup, resend and forgot-password, so the
 *     response time does not reveal whether an account exists
 * @param purgeCron when expired refresh and verification tokens are deleted
 */
@Validated
@ConfigurationProperties("teamboard.auth")
public record AuthProperties(
    @NotNull @Valid RefreshToken refreshToken,
    @NotNull @Valid Password password,
    @NotNull @Valid Lockout lockout,
    @NotNull @Valid EmailLinks emailLinks,
    @NotNull @DurationMax(seconds = 5) Duration minimumResponseTime,
    @NotBlank String purgeCron) {

  public LockoutPolicy lockoutPolicy() {
    return new LockoutPolicy(lockout.maxFailedAttempts(), lockout.duration());
  }

  public SessionLifetime sessionLifetime() {
    return new SessionLifetime(refreshToken.ttl(), refreshToken.maxSessionLifetime());
  }

  /**
   * Refresh-token settings. The cookie's {@code Path} and {@code SameSite=Strict} attributes are
   * deliberately <em>not</em> configurable: loosening them would expose the token to CSRF and to
   * every API request.
   *
   * @param ttl lifetime of each refresh token (sliding: each refresh issues a new one)
   * @param maxSessionLifetime absolute session cap from login, regardless of activity
   * @param cookieName cookie name; restricted to RFC 6265 token characters
   * @param secureCookie whether the cookie carries the {@code Secure} attribute (forced in prod)
   */
  public record RefreshToken(
      @NotNull @DurationMin(hours = 1) @DurationMax(days = 30) Duration ttl,
      @NotNull @DurationMin(hours = 1) @DurationMax(days = 90) Duration maxSessionLifetime,
      @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$") String cookieName,
      boolean secureCookie) {

    @AssertTrue(message = "max-session-lifetime must not be shorter than ttl")
    public boolean isSessionCapAtLeastTokenTtl() {
      return ttl == null || maxSessionLifetime == null || maxSessionLifetime.compareTo(ttl) >= 0;
    }
  }

  /**
   * @param minLength minimum password length; never below the spec's 12 characters
   */
  public record Password(@Min(12) @Max(64) int minLength) {}

  /**
   * @param maxFailedAttempts consecutive failures before the account locks (the spec: 5)
   * @param duration how long the lock lasts (the spec: 15 minutes)
   */
  public record Lockout(
      @Min(3) @Max(20) int maxFailedAttempts,
      @NotNull @DurationMin(minutes = 1) @DurationMax(hours = 24) Duration duration) {}

  /**
   * @param emailVerificationTtl lifetime of email verification links (the spec: 24 hours)
   * @param passwordResetTtl lifetime of password reset links (the spec: 30 minutes)
   * @param emailChangeTtl lifetime of the link confirming a new email address
   */
  public record EmailLinks(
      @NotNull @DurationMin(minutes = 15) @DurationMax(days = 7) Duration emailVerificationTtl,
      @NotNull @DurationMin(minutes = 5) @DurationMax(hours = 2) Duration passwordResetTtl,
      @NotNull @DurationMin(minutes = 5) @DurationMax(hours = 24) Duration emailChangeTtl) {}
}
