package com.teamboard.security.config;

/**
 * Paths of the auth chain, shared by the controllers and the filter chain so a renamed endpoint
 * cannot silently drift out of its {@code permitAll()} rule (it would be denied instead).
 */
public final class AuthEndpoints {

  public static final String BASE = "/api/auth";
  public static final String ALL = BASE + "/**";
  public static final String CSRF = BASE + "/csrf";
  public static final String SIGNUP = BASE + "/signup";
  public static final String LOGIN = BASE + "/login";
  public static final String REFRESH = BASE + "/refresh";
  public static final String VERIFY_EMAIL = BASE + "/verify-email";
  public static final String RESEND_VERIFICATION = BASE + "/verify-email/resend";
  public static final String FORGOT_PASSWORD = BASE + "/password/forgot";
  public static final String RESET_PASSWORD = BASE + "/password/reset";
  public static final String MFA_VERIFY = BASE + "/mfa/verify";
  public static final String EMAIL_CHANGE_CONFIRM = BASE + "/email-change/confirm";
  public static final String OAUTH_PROVIDERS = BASE + "/oauth/providers";
  public static final String OAUTH_EXCHANGE = BASE + "/oauth/exchange";
  public static final String OAUTH_LINK = BASE + "/oauth/link";

  /**
   * HttpOnly cookie binding an OAuth handoff code to the browser that completed the provider
   * sign-in; sent only to {@link #OAUTH_EXCHANGE}.
   */
  public static final String OAUTH_HANDOFF_COOKIE = "tb_oauth_handoff";

  /** Every GET endpoint that is reachable without authentication. */
  static final String[] PUBLIC_GETS = {CSRF, OAUTH_PROVIDERS};

  /** Every POST endpoint that is reachable without authentication. */
  static final String[] PUBLIC_POSTS = {
    SIGNUP,
    LOGIN,
    REFRESH,
    VERIFY_EMAIL,
    RESEND_VERIFICATION,
    FORGOT_PASSWORD,
    RESET_PASSWORD,
    MFA_VERIFY,
    EMAIL_CHANGE_CONFIRM,
    OAUTH_EXCHANGE,
    OAUTH_LINK
  };

  /** Endpoints authenticated by a cookie, and therefore exposed to CSRF. */
  static final String[] COOKIE_AUTHENTICATED = {REFRESH, OAUTH_EXCHANGE};

  private AuthEndpoints() {}
}
