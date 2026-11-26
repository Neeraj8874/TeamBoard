package com.teamboard.auth.application.account;

import com.teamboard.auth.application.VerificationTokens;
import com.teamboard.auth.domain.EmailAlreadyInUseException;
import com.teamboard.auth.domain.InvalidVerificationTokenException;
import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Completes an email change from the link sent to the new address. Links sent to the old address
 * (password reset, verification) stop working: they would otherwise let the previous mailbox take
 * the account back.
 */
@Service
public class EmailChangeConfirmationService {

  private final UserRepository users;
  private final VerificationTokens verificationTokens;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public EmailChangeConfirmationService(
      UserRepository users,
      VerificationTokens verificationTokens,
      Clock clock,
      ApplicationEventPublisher events) {
    this.users = users;
    this.verificationTokens = verificationTokens;
    this.clock = clock;
    this.events = events;
  }

  /**
   * @throws InvalidVerificationTokenException if the link is unknown, expired, used or superseded
   * @throws EmailAlreadyInUseException if the address was registered by someone else meanwhile
   */
  @Transactional
  public void confirm(String rawToken) {
    VerificationToken token =
        verificationTokens.consume(rawToken, VerificationTokenType.EMAIL_CHANGE);
    EmailAddress newEmail = new EmailAddress(token.newEmail().orElseThrow());
    User user =
        users.findByIdForUpdate(token.userId()).orElseThrow(InvalidVerificationTokenException::new);
    if (users.findByEmail(newEmail).filter(other -> !other.id().equals(user.id())).isPresent()) {
      throw new EmailAlreadyInUseException();
    }
    users.update(user.changeEmail(newEmail, clock.instant()));
    for (VerificationTokenType type : VerificationTokenType.values()) {
      verificationTokens.invalidateOutstanding(user.id(), type);
    }
    events.publishEvent(
        new EmailChangedEvent(user.id(), user.email().value(), newEmail.value(), user.name()));
  }
}
