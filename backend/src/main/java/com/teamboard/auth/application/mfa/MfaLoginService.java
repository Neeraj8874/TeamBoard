package com.teamboard.auth.application.mfa;

import com.teamboard.auth.application.SessionStarter;
import com.teamboard.auth.application.TokenPair;
import com.teamboard.auth.application.oauth.OAuthLinker;
import com.teamboard.auth.domain.mfa.InvalidMfaChallengeException;
import com.teamboard.auth.domain.mfa.InvalidMfaCodeException;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import org.springframework.stereotype.Service;

/**
 * The second sign-in step: an {@code mfa_pending} token plus a TOTP or backup code yields the
 * session. Wrong codes count towards the account lockout; the token stays usable until it expires,
 * is used, or the account locks, so a typo does not force the password to be entered again.
 */
@Service
public class MfaLoginService {

  private final MfaChallenges challenges;
  private final SecondFactorCheck secondFactor;
  private final SessionStarter sessions;
  private final OAuthLinker linker;
  private final RateLimiter rateLimiter;

  public MfaLoginService(
      MfaChallenges challenges,
      SecondFactorCheck secondFactor,
      SessionStarter sessions,
      OAuthLinker linker,
      RateLimiter rateLimiter) {
    this.challenges = challenges;
    this.secondFactor = secondFactor;
    this.sessions = sessions;
    this.linker = linker;
    this.rateLimiter = rateLimiter;
  }

  /**
   * @throws InvalidMfaChallengeException if the token is unknown, expired or used
   * @throws InvalidMfaCodeException if the code is wrong or used, or the account is locked
   */
  public TokenPair verify(String mfaToken, String code, ClientContext client) {
    MfaChallenge challenge =
        challenges.find(mfaToken).orElseThrow(InvalidMfaChallengeException::new);
    rateLimiter.enforce(RateLimitPolicy.MFA_PER_ACCOUNT, challenge.userId().toString());
    if (!secondFactor.check(challenge.userId(), code, client)) {
      throw InvalidMfaCodeException.atSignIn();
    }
    if (!challenges.consume(mfaToken)) {
      throw new InvalidMfaChallengeException();
    }
    challenge.link().ifPresent(linker::link);
    return sessions.start(challenge.userId(), client);
  }
}
