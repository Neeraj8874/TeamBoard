package com.teamboard.security.authorization;

import com.teamboard.admin.domain.ImpersonationRestrictedException;
import com.teamboard.security.authentication.AuthenticatedUserToken;
import java.util.function.Supplier;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;

/**
 * Decides {@link NotWhileImpersonating}: an impersonation token gets {@link
 * ImpersonationRestrictedException} (403); every other caller passes on to the endpoint's own
 * check, which already ran (this interceptor is ordered after it).
 */
public class ImpersonationRestrictionAuthorizationManager
    implements AuthorizationManager<MethodInvocation> {

  @Override
  public AuthorizationResult authorize(
      Supplier<Authentication> authentication, MethodInvocation invocation) {
    rejectImpersonation(authentication.get());
    return new AuthorizationDecision(true);
  }

  /** Throws if {@code authentication} is an impersonation. */
  static void rejectImpersonation(Authentication authentication) {
    if (authentication instanceof AuthenticatedUserToken token && token.isImpersonation()) {
      throw new ImpersonationRestrictedException();
    }
  }

  /** Still abstract in Spring Security 6.5 although deprecated; delegates to {@link #authorize}. */
  @Override
  @SuppressWarnings("deprecation")
  public AuthorizationDecision check(
      Supplier<Authentication> authentication, MethodInvocation invocation) {
    return (AuthorizationDecision) authorize(authentication, invocation);
  }
}
