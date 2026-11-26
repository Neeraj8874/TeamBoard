package com.teamboard.auth.infrastructure;

import com.teamboard.user.application.UserProfileService;
import com.teamboard.user.application.UserRepository;
import java.time.Clock;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Password authentication: Argon2id hashing and the {@code DaoAuthenticationProvider}. */
@Configuration(proxyBeanMethods = false)
public class AuthenticationConfig {

  static final String ARGON2_ID = "argon2";

  // OWASP Password Storage Cheat Sheet, Argon2id first option: m=19 MiB, t=2, p=1.
  private static final int SALT_LENGTH_BYTES = 16;
  private static final int HASH_LENGTH_BYTES = 32;
  private static final int PARALLELISM = 1;
  private static final int MEMORY_KIB = 19_456;
  private static final int ITERATIONS = 2;

  /**
   * Argon2id behind {@link DelegatingPasswordEncoder}: hashes are stored as {@code {argon2}...}, so
   * a future algorithm or parameter change only adds a new id here. Existing hashes keep verifying
   * and are re-encoded on the user's next login ({@code UserDetailsPasswordService}).
   */
  @Bean
  public PasswordEncoder passwordEncoder() {
    Argon2PasswordEncoder argon2 =
        new Argon2PasswordEncoder(
            SALT_LENGTH_BYTES, HASH_LENGTH_BYTES, PARALLELISM, MEMORY_KIB, ITERATIONS);
    return new DelegatingPasswordEncoder(ARGON2_ID, Map.of(ARGON2_ID, argon2));
  }

  /**
   * The login {@link AuthenticationManager}.
   *
   * <p>The lock check runs <em>after</em> the password check (Spring's default runs it before).
   * Otherwise a locked account would answer faster than an unlocked one, revealing the lock, and so
   * the account's existence, through timing.
   */
  @Bean
  public AuthenticationManager authenticationManager(
      UserRepository users,
      UserProfileService profiles,
      PasswordEncoder passwordEncoder,
      Clock clock) {
    AccountUserDetailsService userDetails = new AccountUserDetailsService(users, profiles, clock);
    DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetails);
    provider.setPasswordEncoder(passwordEncoder);
    provider.setUserDetailsPasswordService(userDetails);
    provider.setPreAuthenticationChecks(account -> {});
    provider.setPostAuthenticationChecks(account -> {
      if (!account.isAccountNonLocked()) {
        throw new LockedException("Account is locked");
      }
    });
    return new ProviderManager(provider);
  }
}
