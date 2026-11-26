package com.teamboard.security.config;

import org.springframework.core.Ordered;

/**
 * Evaluation order of the {@code SecurityFilterChain} beans. The first chain whose {@code
 * securityMatcher} matches handles the request, so specific chains come first and the deny-all
 * catch-all is always last.
 */
public final class SecurityChainOrder {

  // Spaced so further chains can slot in.
  /** {@code /api/auth/**}: public auth endpoints and the cookie-based refresh. */
  public static final int AUTH = 10;

  /** {@code /api/**}: stateless, access-token authenticated. Must follow {@link #AUTH}. */
  public static final int API = 20;

  /** {@code /oauth2/**}, {@code /login/oauth2/**}: the browser side of OAuth sign-in. */
  public static final int OAUTH2_LOGIN = 30;

  public static final int ACTUATOR = 40;
  public static final int API_DOCS = 50;
  public static final int CATCH_ALL = Ordered.LOWEST_PRECEDENCE;

  private SecurityChainOrder() {}
}
