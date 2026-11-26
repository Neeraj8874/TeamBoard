package com.teamboard.auth.application;

import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * "Forgot password": emails a reset link if the address has an account. The response and its
 * duration are the same either way, so this endpoint cannot be used to discover accounts.
 */
@Service
public class PasswordResetRequestService {

  private final UserRepository users;
  private final VerificationTokens verificationTokens;
  private final RateLimiter rateLimiter;
  private final ResponseTimeEqualizer equalizer;
  private final ApplicationEventPublisher events;
  private final AuthProperties properties;

  public PasswordResetRequestService(
      UserRepository users,
      VerificationTokens verificationTokens,
      RateLimiter rateLimiter,
      ResponseTimeEqualizer equalizer,
      ApplicationEventPublisher events,
      AuthProperties properties) {
    this.users = users;
    this.verificationTokens = verificationTokens;
    this.rateLimiter = rateLimiter;
    this.equalizer = equalizer;
    this.events = events;
    this.properties = properties;
  }

  /** Emails a reset link to {@code rawEmail} if it belongs to an account. */
  public void requestReset(String rawEmail) {
    EmailAddress email = new EmailAddress(rawEmail);
    rateLimiter.enforce(RateLimitPolicy.PASSWORD_RESET_PER_ACCOUNT, email.value());
    equalizer.runPaddedInTransaction(() -> users.findByEmail(email).ifPresent(this::sendLink));
  }

  private void sendLink(User user) {
    String token =
        verificationTokens.issue(
            user.id(),
            VerificationTokenType.PASSWORD_RESET,
            properties.emailLinks().passwordResetTtl());
    events.publishEvent(
        new PasswordResetRequestedEvent(
            user.email().value(), user.name(), token, properties.emailLinks().passwordResetTtl()));
  }
}
