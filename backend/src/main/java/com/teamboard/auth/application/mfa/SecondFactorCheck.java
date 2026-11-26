package com.teamboard.auth.application.mfa;

import com.teamboard.auth.application.LoginAttemptRecorder;
import com.teamboard.common.web.ClientContext;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * A second-factor attempt with the same brute-force defence as a password: every wrong code counts
 * towards the account lockout, and a locked account accepts no code at all. A correct code clears
 * the failure count, because it completes the sign-in.
 *
 * <p>Returns a boolean instead of throwing so the failure count commits; callers throw afterwards.
 */
@Component
public class SecondFactorCheck {

  private final UserRepository users;
  private final SecondFactorVerifier verifier;
  private final LoginAttemptRecorder attempts;
  private final Clock clock;

  public SecondFactorCheck(
      UserRepository users,
      SecondFactorVerifier verifier,
      LoginAttemptRecorder attempts,
      Clock clock) {
    this.users = users;
    this.verifier = verifier;
    this.attempts = attempts;
    this.clock = clock;
  }

  /** Whether {@code code} is a valid, unused second factor of {@code userId}. */
  @Transactional
  public boolean check(UUID userId, String code, ClientContext client) {
    Optional<User> user = users.findByIdForUpdate(userId);
    if (user.isEmpty() || user.get().isLockedAt(clock.instant())) {
      return false;
    }
    Optional<User> accepted = verifier.verify(user.get(), code);
    if (accepted.isPresent()) {
      users.update(accepted.get().recordSuccessfulLogin());
      return true;
    }
    attempts.recordFailure(user.get(), client);
    return false;
  }
}
