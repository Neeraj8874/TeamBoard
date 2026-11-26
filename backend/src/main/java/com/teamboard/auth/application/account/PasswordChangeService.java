package com.teamboard.auth.application.account;

import com.teamboard.auth.application.NewPasswords;
import com.teamboard.auth.application.PasswordChangedEvent;
import com.teamboard.auth.application.SessionRevocationReason;
import com.teamboard.auth.application.SessionRevoker;
import com.teamboard.auth.application.VerificationTokens;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.user.application.UserNotFoundException;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A signed-in user sets a new password (or a first one, for an account created through OAuth). Sudo
 * mode at the endpoint is the proof of identity, so the old password is not asked again.
 */
@Service
public class PasswordChangeService {

  private final UserRepository users;
  private final NewPasswords newPasswords;
  private final VerificationTokens verificationTokens;
  private final SessionRevoker sessions;
  private final ApplicationEventPublisher events;

  public PasswordChangeService(
      UserRepository users,
      NewPasswords newPasswords,
      VerificationTokens verificationTokens,
      SessionRevoker sessions,
      ApplicationEventPublisher events) {
    this.users = users;
    this.newPasswords = newPasswords;
    this.verificationTokens = verificationTokens;
    this.sessions = sessions;
    this.events = events;
  }

  /**
   * Replaces the password, ends every other session and any outstanding reset link, and notifies
   * the owner. The current session stays signed in.
   *
   * @throws com.teamboard.auth.domain.WeakPasswordException if the policy rejects the password
   */
  @Transactional
  public void changePassword(UUID userId, UUID currentSessionId, String newPassword) {
    User user = users.findByIdForUpdate(userId).orElseThrow(UserNotFoundException::new);
    users.update(user.changePassword(newPasswords.validateAndHash(newPassword, user.email())));
    verificationTokens.invalidateOutstanding(userId, VerificationTokenType.PASSWORD_RESET);
    sessions.revokeOtherSessions(
        userId, currentSessionId, SessionRevocationReason.PASSWORD_CHANGED);
    events.publishEvent(PasswordChangedEvent.changed(userId, user.email().value(), user.name()));
  }
}
