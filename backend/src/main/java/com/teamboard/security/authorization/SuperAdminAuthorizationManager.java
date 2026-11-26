package com.teamboard.security.authorization;

import com.teamboard.security.authentication.AuthenticatedUserToken;
import com.teamboard.user.application.UserDirectoryService;
import java.util.function.Supplier;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;

/**
 * Decides {@link RequireSuperAdmin} (methods) and the Actuator chain (requests): granted only to a
 * signed-in user, not impersonating anyone, whose {@code is_super_admin} flag is set in the
 * database right now. API keys and impersonation tokens never qualify.
 *
 * @param <T> the secured object (method invocation or HTTP request)
 */
public class SuperAdminAuthorizationManager<T> implements AuthorizationManager<T> {

  private final Supplier<UserDirectoryService> users;

  /**
   * @param users resolved lazily: method-security advisors are created before the data layer
   */
  public SuperAdminAuthorizationManager(Supplier<UserDirectoryService> users) {
    this.users = users;
  }

  @Override
  public AuthorizationResult authorize(Supplier<Authentication> authentication, T object) {
    Authentication caller = authentication.get();
    boolean granted =
        caller instanceof AuthenticatedUserToken token
            && !token.isImpersonation()
            && users.get().isSuperAdmin(token.getPrincipal().userId());
    return new AuthorizationDecision(granted);
  }

  /** Still abstract in Spring Security 6.5 although deprecated; delegates to {@link #authorize}. */
  @Override
  @SuppressWarnings("deprecation")
  public AuthorizationDecision check(Supplier<Authentication> authentication, T object) {
    return (AuthorizationDecision) authorize(authentication, object);
  }
}
