package com.teamboard.auth.domain;

/** What an emailed link proves or authorises. A token of one type never works for another. */
public enum VerificationTokenType {
  /** Proves ownership of the email address given at signup. */
  EMAIL_VERIFY,
  /** Authorises setting a new password without knowing the old one. */
  PASSWORD_RESET,
  /** Proves ownership of the new address in an email change; the token carries that address. */
  EMAIL_CHANGE
}
