package com.teamboard.security.ratelimit;

/**
 * Every rate-limited action, keyed either by client IP (applied by {@link RateLimitInterceptor}
 * from {@link RateLimited}) or by account (applied by the service once it knows the email or user
 * id). Limits per policy come from {@link RateLimitProperties}; a policy without a configured limit
 * stops the application at startup.
 */
public enum RateLimitPolicy {
  LOGIN_PER_IP,
  LOGIN_PER_ACCOUNT,
  SIGNUP_PER_IP,
  SIGNUP_PER_ACCOUNT,
  PASSWORD_RESET_PER_IP,
  PASSWORD_RESET_PER_ACCOUNT,
  EMAIL_VERIFICATION_PER_IP,
  EMAIL_VERIFICATION_PER_ACCOUNT,
  REFRESH_PER_IP,
  REAUTHENTICATION_PER_ACCOUNT,
  INVITATION_PER_USER,
  MFA_PER_IP,
  MFA_PER_ACCOUNT,
  OAUTH_FLOW_PER_IP,
  OAUTH_EXCHANGE_PER_IP,
  OAUTH_LINK_PER_IP,
  OAUTH_LINK_PER_ACCOUNT,
  EMAIL_CHANGE_PER_USER
}
