package com.teamboard.auth.application;

import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** The transactional part of signup: create the account or notify the existing owner. */
@Component
public class AccountRegistrar {

  private final UserRepository users;
  private final VerificationTokens verificationTokens;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;
  private final AuthProperties properties;

  public AccountRegistrar(
      UserRepository users,
      VerificationTokens verificationTokens,
      IdGenerator ids,
      Clock clock,
      ApplicationEventPublisher events,
      AuthProperties properties) {
    this.users = users;
    this.verificationTokens = verificationTokens;
    this.ids = ids;
    this.clock = clock;
    this.events = events;
    this.properties = properties;
  }

  /**
   * Both outcomes publish exactly one email event, so the caller's response (and the mail volume an
   * observer could see) is the same for new and existing addresses.
   */
  @Transactional
  public void register(EmailAddress email, String name, String passwordHash) {
    Optional<User> existing = users.findByEmail(email);
    if (existing.isPresent()) {
      events.publishEvent(
          new ExistingAccountSignupAttemptedEvent(email.value(), existing.get().name()));
      return;
    }
    User user = User.register(ids.newId(), email, name, passwordHash, clock.instant());
    users.add(user);
    String token =
        verificationTokens.issue(
            user.id(),
            VerificationTokenType.EMAIL_VERIFY,
            properties.emailLinks().emailVerificationTtl());
    events.publishEvent(
        new EmailVerificationRequestedEvent(
            email.value(), name, token, properties.emailLinks().emailVerificationTtl()));
  }
}
