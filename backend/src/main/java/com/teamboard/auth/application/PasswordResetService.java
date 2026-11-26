package com.teamboard.auth.application;

import com.teamboard.auth.domain.InvalidVerificationTokenException;
import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Completes a password reset from an emailed link. Requesting the link is {@link
 * PasswordResetRequestService}.
 */
@Service
public class PasswordResetService {

  private final UserRepository users;
  private final VerificationTokens verificationTokens;
  private final NewPasswords newPasswords;
  private final SessionRevoker sessions;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public PasswordResetService(
      UserRepository users,
      VerificationTokens verificationTokens,
      NewPasswords newPasswords,
      SessionRevoker sessions,
      Clock clock,
      ApplicationEventPublisher events) {
    this.users = users;
    this.verificationTokens = verificationTokens;
    this.newPasswords = newPasswords;
    this.sessions = sessions;
    this.clock = clock;
    this.events = events;
  }

  /**
   * Sets a new password and ends every session, so whoever may have known the old password (or
   * stolen a session) is locked out. The link also proves mailbox control, so it verifies the email
   * address and lifts any lockout. The policy is checked before anything is written: a rejected
   * password rolls back and leaves the link usable.
   */
  @Transactional
  public void resetPassword(String rawToken, String newPassword) {
    VerificationToken token =
        verificationTokens.consume(rawToken, VerificationTokenType.PASSWORD_RESET);
    User user =
        users.findByIdForUpdate(token.userId()).orElseThrow(InvalidVerificationTokenException::new);
    String newHash = newPasswords.validateAndHash(newPassword, user.email());
    User updated = user.changePassword(newHash).verifyEmail(clock.instant());
    users.update(updated);
    verificationTokens.invalidateOutstanding(user.id(), VerificationTokenType.PASSWORD_RESET);
    sessions.revokeAllSessions(user.id(), SessionRevocationReason.PASSWORD_RESET);
    events.publishEvent(PasswordChangedEvent.reset(user.id(), user.email().value(), user.name()));
  }
}
