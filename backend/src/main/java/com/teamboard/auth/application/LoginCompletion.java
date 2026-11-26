package com.teamboard.auth.application;

import com.teamboard.auth.application.mfa.MfaChallenge;
import com.teamboard.auth.application.mfa.MfaChallenges;
import com.teamboard.auth.application.mfa.MfaProperties;
import com.teamboard.auth.application.oauth.OAuthLinker;
import com.teamboard.auth.application.oauth.PendingLink;
import com.teamboard.auth.domain.InvalidCredentialsException;
import com.teamboard.common.web.ClientContext;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Decides what follows a successful first factor (password or OAuth provider): a second-factor
 * challenge if the account has MFA, otherwise the session itself.
 *
 * <p>The failure count is cleared only when the sign-in is complete. Clearing it after the password
 * of an MFA account would let someone who knows the password guess codes forever, re-entering the
 * password every few attempts.
 */
@Component
public class LoginCompletion {

  private final UserRepository users;
  private final LoginAttemptRecorder attempts;
  private final SessionStarter sessions;
  private final MfaChallenges challenges;
  private final MfaProperties mfaProperties;
  private final OAuthLinker linker;

  public LoginCompletion(
      UserRepository users,
      LoginAttemptRecorder attempts,
      SessionStarter sessions,
      MfaChallenges challenges,
      MfaProperties mfaProperties,
      OAuthLinker linker) {
    this.users = users;
    this.attempts = attempts;
    this.sessions = sessions;
    this.challenges = challenges;
    this.mfaProperties = mfaProperties;
    this.linker = linker;
  }

  /** Completes a sign-in whose first factor has just succeeded. */
  public LoginOutcome complete(UUID userId, ClientContext client) {
    return complete(userId, Optional.empty(), client);
  }

  /**
   * As {@link #complete(UUID, ClientContext)}, also creating {@code link} once the user is fully
   * authenticated (immediately without MFA, after the second factor with it).
   */
  public LoginOutcome complete(UUID userId, Optional<PendingLink> link, ClientContext client) {
    User user = users.findById(userId).orElseThrow(InvalidCredentialsException::new);
    if (user.isMfaEnabled()) {
      Duration ttl = mfaProperties.challengeTtl();
      return new LoginOutcome.MfaRequired(
          challenges.issue(new MfaChallenge(userId, link), ttl), ttl);
    }
    link.ifPresent(linker::link);
    attempts.recordSuccess(userId);
    return new LoginOutcome.Authenticated(sessions.start(userId, client));
  }
}
