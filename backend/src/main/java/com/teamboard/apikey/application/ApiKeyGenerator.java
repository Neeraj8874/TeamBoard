package com.teamboard.apikey.application;

import com.teamboard.apikey.domain.ApiKeyCredential;
import com.teamboard.common.crypto.Base32;
import java.security.SecureRandom;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Creates fresh API-key credentials from a CSPRNG: a 60-bit prefix and a 256-bit secret. */
@Component
public class ApiKeyGenerator {

  static final int PREFIX_BYTES = 8;
  static final int SECRET_BYTES = 32;

  private final SecureRandom random = new SecureRandom();

  public ApiKeyCredential newCredential() {
    String prefix = encode(PREFIX_BYTES).substring(0, ApiKeyCredential.PREFIX_LENGTH);
    return new ApiKeyCredential(prefix, encode(SECRET_BYTES));
  }

  private String encode(int bytes) {
    byte[] value = new byte[bytes];
    random.nextBytes(value);
    return Base32.encode(value).toLowerCase(Locale.ROOT);
  }
}
