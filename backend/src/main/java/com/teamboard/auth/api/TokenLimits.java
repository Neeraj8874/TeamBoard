package com.teamboard.auth.api;

/** Input size limits for opaque tokens (ours are 43 characters) and one-time codes. */
final class TokenLimits {

  static final int MAX_TOKEN_LENGTH = 128;

  /** TOTP codes are 6 digits, backup codes 16 characters plus separators. */
  static final int MAX_CODE_LENGTH = 32;

  private TokenLimits() {}
}
