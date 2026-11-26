package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.PasswordHasher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** {@link PasswordHasher} backed by the application's {@link PasswordEncoder} (Argon2id). */
@Component
class Argon2PasswordHasher implements PasswordHasher {

  private final PasswordEncoder passwordEncoder;

  Argon2PasswordHasher(PasswordEncoder passwordEncoder) {
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public String hash(String rawPassword) {
    return passwordEncoder.encode(rawPassword);
  }
}
