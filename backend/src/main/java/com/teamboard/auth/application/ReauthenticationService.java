package com.teamboard.auth.application;

import com.teamboard.auth.domain.ReauthenticationFailedException;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Sudo mode: the signed-in user proves their credentials again (password, plus a TOTP or backup
 * code when MFA is on), and their current session may perform sensitive actions
 * ({@code @RequiresRecentAuth}) for the next few minutes.
 *
 * <p>A stolen access token must not become a password or code oracle, so this path has the same
 * defences as login: a per-account rate limit, and every wrong password or code counts towards the
 * lockout.
 */
@Service
public class ReauthenticationService {

  private final CredentialCheck credentials;
  private final UserRepository users;
  private final RecentAuthentication recentAuthentication;
  private final RateLimiter rateLimiter;
  private final ApplicationEventPublisher events;

  public ReauthenticationService(
      CredentialCheck credentials,
      UserRepository users,
      RecentAuthentication recentAuthentication,
      RateLimiter rateLimiter,
      ApplicationEventPublisher events) {
    this.credentials = credentials;
    this.users = users;
    this.recentAuthentication = recentAuthentication;
    this.rateLimiter = rateLimiter;
    this.events = events;
  }

  /**
   * Checks the credentials of {@code userId} and puts {@code sessionId} into sudo mode.
   *
   * @throws ReauthenticationFailedException for a wrong or missing factor or a locked account alike
   */
  public void reauthenticate(
      UUID userId, UUID sessionId, ReauthenticationCredentials presented, ClientContext client) {
    rateLimiter.enforce(RateLimitPolicy.REAUTHENTICATION_PER_ACCOUNT, userId.toString());
    User user = users.findById(userId).orElseThrow(ReauthenticationFailedException::new);
    if (!credentials.verify(user, presented, client)) {
      throw new ReauthenticationFailedException();
    }
    recentAuthentication.record(sessionId);
    events.publishEvent(new ReauthenticatedEvent(userId, sessionId));
  }
}
