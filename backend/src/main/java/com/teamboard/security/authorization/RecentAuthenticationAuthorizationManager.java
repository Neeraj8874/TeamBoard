package com.teamboard.security.authorization;

import com.teamboard.auth.application.RecentAuthentication;
import com.teamboard.auth.domain.ReauthenticationRequiredException;
import com.teamboard.security.authentication.AuthenticatedUser;
import java.util.function.Supplier;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;

/**
 * Decides {@link RequiresRecentAuth}: a user whose session re-authenticated recently passes; any
 * other user gets {@link ReauthenticationRequiredException} (403 with a problem type the SPA turns
 * into a password prompt); an impersonator gets {@code not-allowed-while-impersonating}; a caller
 * that is not a signed-in user (an API key) is denied.
 */
public class RecentAuthenticationAuthorizationManager
    implements AuthorizationManager<MethodInvocation> {

  private final Supplier<RecentAuthentication> recentAuthentication;

  /**
   * @param recentAuthentication resolved lazily: method-security advisors are created early
   */
  public RecentAuthenticationAuthorizationManager(
      Supplier<RecentAuthentication> recentAuthentication) {
    this.recentAuthentication = recentAuthentication;
  }

  @Override
  public AuthorizationResult authorize(
      Supplier<Authentication> authentication, MethodInvocation invocation) {
    Authentication caller = authentication.get();
    if (!(caller.getPrincipal() instanceof AuthenticatedUser user)) {
      return new AuthorizationDecision(false);
    }
    // An impersonator cannot prove the user's password, so would only ever see a prompt.
    ImpersonationRestrictionAuthorizationManager.rejectImpersonation(caller);
    if (!recentAuthentication.get().isRecent(user.sessionId())) {
      throw new ReauthenticationRequiredException();
    }
    return new AuthorizationDecision(true);
  }

  /** Still abstract in Spring Security 6.5 although deprecated; delegates to {@link #authorize}. */
  @Override
  @SuppressWarnings("deprecation")
  public AuthorizationDecision check(
      Supplier<Authentication> authentication, MethodInvocation invocation) {
    return (AuthorizationDecision) authorize(authentication, invocation);
  }
}
