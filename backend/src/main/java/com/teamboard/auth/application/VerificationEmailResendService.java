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
 * Sends a fresh verification link if the address belongs to an unverified account; otherwise does
 * nothing. The caller cannot tell which happened: same response, same duration.
 */
@Service
public class VerificationEmailResendService {

  private final UserRepository users;
  private final VerificationTokens verificationTokens;
  private final RateLimiter rateLimiter;
  private final ResponseTimeEqualizer equalizer;
  private final ApplicationEventPublisher events;
  private final AuthProperties properties;

  public VerificationEmailResendService(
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

  /** Re-sends the verification link to {@code rawEmail} when appropriate. */
  public void resend(String rawEmail) {
    EmailAddress email = new EmailAddress(rawEmail);
    rateLimiter.enforce(RateLimitPolicy.EMAIL_VERIFICATION_PER_ACCOUNT, email.value());
    equalizer.runPaddedInTransaction(() ->
        users.findByEmail(email).filter(user -> !user.isEmailVerified()).ifPresent(this::sendLink));
  }

  private void sendLink(User user) {
    String token =
        verificationTokens.issue(
            user.id(),
            VerificationTokenType.EMAIL_VERIFY,
            properties.emailLinks().emailVerificationTtl());
    events.publishEvent(
        new EmailVerificationRequestedEvent(
            user.email().value(),
            user.name(),
            token,
            properties.emailLinks().emailVerificationTtl()));
  }
}
