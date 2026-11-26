package com.teamboard.auth.application;

/** Why sessions were ended. */
public enum SessionRevocationReason {
  LOGOUT,
  LOGOUT_ALL,
  REVOKED_BY_USER,
  PASSWORD_RESET,
  TOKEN_REUSE,
  PASSWORD_CHANGED,
  MFA_ENABLED
}
