package com.teamboard.auth.application;

import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.user.domain.EmailAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Self-service registration without user enumeration.
 *
 * <p>The response is identical whether or not the email is taken: a new address gets a verification
 * link, an existing one gets a notice ("someone tried to sign up with your address"). The password
 * is hashed on both paths and the operation is padded to a fixed duration, so timing does not tell
 * the two apart either. Policy and rate-limit checks run first: their outcome does not depend on
 * whether the account exists.
 */
@Service
public class SignupService {

  private static final Logger LOG = LoggerFactory.getLogger(SignupService.class);

  private final AccountRegistrar registrar;
  private final NewPasswords newPasswords;
  private final RateLimiter rateLimiter;
  private final ResponseTimeEqualizer equalizer;

  public SignupService(
      AccountRegistrar registrar,
      NewPasswords newPasswords,
      RateLimiter rateLimiter,
      ResponseTimeEqualizer equalizer) {
    this.registrar = registrar;
    this.newPasswords = newPasswords;
    this.rateLimiter = rateLimiter;
    this.equalizer = equalizer;
  }

  /** Registers the account (or notifies the existing owner) and emails the outcome. */
  public void signUp(SignupCommand command) {
    EmailAddress email = new EmailAddress(command.email());
    rateLimiter.enforce(RateLimitPolicy.SIGNUP_PER_ACCOUNT, email.value());
    newPasswords.checkPolicy(command.password(), email);
    equalizer.runPadded(() -> hashAndRegister(email, command));
  }

  private void hashAndRegister(EmailAddress email, SignupCommand command) {
    String passwordHash = newPasswords.hash(command.password());
    try {
      registrar.register(email, command.name(), passwordHash);
    } catch (DataIntegrityViolationException concurrentDuplicate) {
      // A parallel signup for the same address won the unique index. That request sends the
      // verification email; this one must answer exactly like any other existing-address signup.
      LOG.info("Concurrent signup for an already registered address; answered as accepted");
    }
  }
}
