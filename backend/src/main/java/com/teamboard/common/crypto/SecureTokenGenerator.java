package com.teamboard.common.crypto;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;

/**
 * Creates opaque bearer secrets (refresh tokens, email links): 256 bits from {@link SecureRandom},
 * base64url-encoded without padding so they are safe in cookies, JSON and URL fragments.
 */
@Component
public class SecureTokenGenerator {

  static final int TOKEN_BYTES = 32;

  private final SecureRandom random = new SecureRandom();

  /** Returns a fresh 256-bit random token (43 characters). */
  public String newToken() {
    byte[] bytes = new byte[TOKEN_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
