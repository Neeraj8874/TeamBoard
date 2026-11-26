package com.teamboard.auth.application.account;

import com.teamboard.auth.application.AuthProperties;
import com.teamboard.auth.application.ResponseTimeEqualizer;
import com.teamboard.auth.application.VerificationTokens;
import com.teamboard.auth.domain.EmailUnchangedException;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.user.application.UserNotFoundException;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Starts an email change: a link to the new address, which the user must follow. Until then the
 * account keeps its old address. The answer is the same whether or not the new address is taken.
 */
@Service
public class EmailChangeService {

  private final UserRepository users;
  private final VerificationTokens verificationTokens;
  private final RateLimiter rateLimiter;
  private final ResponseTimeEqualizer equalizer;
  private final ApplicationEventPublisher events;
  private final AuthProperties properties;

  public EmailChangeService(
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

  /**
   * @throws EmailUnchangedException if {@code rawNewEmail} is the current address
   */
  public void requestChange(UUID userId, String rawNewEmail) {
    EmailAddress newEmail = new EmailAddress(rawNewEmail);
    rateLimiter.enforce(RateLimitPolicy.EMAIL_CHANGE_PER_USER, userId.toString());
    User user = users.findById(userId).orElseThrow(UserNotFoundException::new);
    if (user.email().equals(newEmail)) {
      throw new EmailUnchangedException();
    }
    equalizer.runPaddedInTransaction(() -> notify(user, newEmail));
  }

  private void notify(User user, EmailAddress newEmail) {
    users
        .findByEmail(newEmail)
        .ifPresentOrElse(
            owner ->
                events.publishEvent(
                    new EmailAlreadyRegisteredNoticeEvent(owner.email().value(), owner.name())),
            () -> sendLink(user, newEmail));
  }

  private void sendLink(User user, EmailAddress newEmail) {
    String token =
        verificationTokens.issueEmailChange(
            user.id(), newEmail.value(), properties.emailLinks().emailChangeTtl());
    events.publishEvent(
        new EmailChangeRequestedEvent(
            newEmail.value(), user.name(), token, properties.emailLinks().emailChangeTtl()));
  }
}
