package com.teamboard.security.oauth;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

/** The one failure extractors raise for unusable provider data. */
final class UserInfoErrors {

  static final String INVALID_USER_INFO = "invalid_user_info_response";

  private UserInfoErrors() {}

  static OAuth2AuthenticationException invalid(String description) {
    return new OAuth2AuthenticationException(new OAuth2Error(INVALID_USER_INFO, description, null));
  }

  static OAuth2AuthenticationException invalid(String description, Throwable cause) {
    return new OAuth2AuthenticationException(
        new OAuth2Error(INVALID_USER_INFO, description, null), cause);
  }

  static String requireString(Object value, String attribute) {
    if (value == null || value.toString().isBlank()) {
      throw invalid("Provider response lacks " + attribute);
    }
    return value.toString();
  }

  static String stringOrNull(Object value) {
    return value == null ? null : value.toString();
  }
}
