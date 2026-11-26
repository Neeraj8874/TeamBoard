package com.teamboard.auth.application;

import com.teamboard.common.web.ClientContext;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.InvalidEmailAddressException;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Account lockout bookkeeping. Each method runs in its own transaction, separate from the failed
 * authentication itself, and reads the user row with a lock so parallel guesses are all counted.
 */
@Component
public class LoginAttemptRecorder {

  private final UserRepository users;
  private final AuthProperties properties;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  public LoginAttemptRecorder(
      UserRepository users,
      AuthProperties properties,
      ApplicationEventPublisher events,
      Clock clock) {
    this.users = users;
    this.properties = properties;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Counts a wrong password. Failures while the account is already locked are not counted, so an
   * attacker cannot extend a lock indefinitely; they only learn nothing.
   */
  @Transactional
  public void recordFailure(String rawEmail, ClientContext client) {
    Optional<User> target = parse(rawEmail).flatMap(users::findByEmailForUpdate);
    events.publishEvent(new LoginFailedEvent(target.map(User::id), client.ipAddress()));
    target.ifPresent(this::countFailure);
  }

  /**
   * Counts a wrong second-factor code of {@code user}, whose row the caller has locked. Same rules
   * as a wrong password: one shared counter, so passwords and codes together get five attempts.
   */
  @Transactional
  public void recordFailure(User user, ClientContext client) {
    events.publishEvent(new LoginFailedEvent(Optional.of(user.id()), client.ipAddress()));
    countFailure(user);
  }

  /** A successful login clears any failure count. */
  @Transactional
  public void recordSuccess(UUID userId) {
    users
        .findByIdForUpdate(userId)
        .filter(user -> user.failedLoginCount() > 0 || user.lockedUntil().isPresent())
        .map(User::recordSuccessfulLogin)
        .ifPresent(users::update);
  }

  private void countFailure(User user) {
    Instant now = clock.instant();
    if (user.isLockedAt(now)) {
      return;
    }
    User updated = user.recordFailedLogin(now, properties.lockoutPolicy());
    users.update(updated);
    if (updated.isLockedAt(now)) {
      events.publishEvent(
          new AccountLockedEvent(
              user.id(), user.email().value(), user.name(), updated.lockedUntil().orElseThrow()));
    }
  }

  private static Optional<EmailAddress> parse(String rawEmail) {
    try {
      return Optional.of(new EmailAddress(rawEmail));
    } catch (InvalidEmailAddressException notAnEmail) {
      return Optional.empty();
    }
  }
}
