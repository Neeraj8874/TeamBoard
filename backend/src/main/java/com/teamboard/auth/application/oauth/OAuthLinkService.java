package com.teamboard.auth.application.oauth;

import com.teamboard.auth.application.LoginCompletion;
import com.teamboard.auth.application.LoginOutcome;
import com.teamboard.auth.application.PasswordCheck;
import com.teamboard.auth.domain.InvalidCredentialsException;
import com.teamboard.auth.domain.oauth.InvalidLinkTokenException;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Explicit account linking: the user proves they own the existing account by entering its password.
 * Same defences as login (rate limit, lockout). With MFA, the link is created only after the second
 * factor as well.
 */
@Service
public class OAuthLinkService {

  private final OAuthGrantStore grants;
  private final UserRepository users;
  private final PasswordCheck passwordCheck;
  private final LoginCompletion completion;
  private final RateLimiter rateLimiter;

  public OAuthLinkService(
      OAuthGrantStore grants,
      UserRepository users,
      PasswordCheck passwordCheck,
      LoginCompletion completion,
      RateLimiter rateLimiter) {
    this.grants = grants;
    this.users = users;
    this.passwordCheck = passwordCheck;
    this.completion = completion;
    this.rateLimiter = rateLimiter;
  }

  /**
   * @throws InvalidLinkTokenException if the link token is unknown, expired or used
   * @throws InvalidCredentialsException if the password is wrong or the account is locked
   */
  public LoginOutcome link(String linkToken, String password, ClientContext client) {
    PendingLink link = grants.findLink(linkToken).orElseThrow(InvalidLinkTokenException::new);
    rateLimiter.enforce(RateLimitPolicy.OAUTH_LINK_PER_ACCOUNT, link.userId().toString());
    User user = users.findById(link.userId()).orElseThrow(InvalidLinkTokenException::new);
    if (!passwordCheck.matches(user, password, client)) {
      throw new InvalidCredentialsException();
    }
    if (!grants.consumeLink(linkToken)) {
      throw new InvalidLinkTokenException();
    }
    return completion.complete(user.id(), Optional.of(link), client);
  }
}
