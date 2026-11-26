package com.teamboard.auth.application;

import com.teamboard.auth.domain.PasswordPolicy;
import com.teamboard.user.domain.EmailAddress;
import org.springframework.stereotype.Component;

/** The one way a new password enters the system: policy check first, then Argon2 hash. */
@Component
public class NewPasswords {

  private final PasswordPolicy policy;
  private final PasswordHasher hasher;

  public NewPasswords(PasswordPolicy policy, PasswordHasher hasher) {
    this.policy = policy;
    this.hasher = hasher;
  }

  /**
   * @throws com.teamboard.auth.domain.WeakPasswordException if the policy rejects the password
   */
  public void checkPolicy(String rawPassword, EmailAddress owner) {
    policy.check(rawPassword, owner);
  }

  /** Hashes a password that has already passed {@link #checkPolicy}. */
  public String hash(String rawPassword) {
    return hasher.hash(rawPassword);
  }

  /** Checks the policy and returns the hash. */
  public String validateAndHash(String rawPassword, EmailAddress owner) {
    checkPolicy(rawPassword, owner);
    return hash(rawPassword);
  }
}
