package com.teamboard.auth.application;

import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Confirms email ownership via the emailed link. */
@Service
public class EmailVerificationService {

  private final UserRepository users;
  private final VerificationTokens verificationTokens;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  public EmailVerificationService(
      UserRepository users,
      VerificationTokens verificationTokens,
      ApplicationEventPublisher events,
      Clock clock) {
    this.users = users;
    this.verificationTokens = verificationTokens;
    this.events = events;
    this.clock = clock;
  }

  /** Consumes the link token and marks the address verified. */
  @Transactional
  public void verify(String rawToken) {
    VerificationToken token =
        verificationTokens.consume(rawToken, VerificationTokenType.EMAIL_VERIFY);
    users
        .findByIdForUpdate(token.userId())
        .map(user -> user.verifyEmail(clock.instant()))
        .ifPresent(this::saveVerified);
  }

  private void saveVerified(User user) {
    users.update(user);
    events.publishEvent(new EmailVerifiedEvent(user.id()));
  }
}
