package com.teamboard.notification.application;

/**
 * Partially hides an address in a notice: {@code jane.doe@example.com} → {@code j***@example.com}.
 */
final class EmailMasking {

  private static final String HIDDEN = "***";

  private EmailMasking() {}

  static String mask(String email) {
    int at = email.indexOf('@');
    if (at <= 0) {
      return HIDDEN;
    }
    return email.charAt(0) + HIDDEN + email.substring(at);
  }
}
