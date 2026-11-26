package com.teamboard.auth.infrastructure;

import com.teamboard.user.application.UserProfileService;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.InvalidEmailAddressException;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.util.Optional;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * Loads accounts for {@code DaoAuthenticationProvider} and stores upgraded password hashes.
 *
 * <p>Accounts without a password (OAuth-only, Phase 4) are reported as not found, so the provider
 * runs its dummy hash comparison and the response is indistinguishable from an unknown email.
 */
class AccountUserDetailsService implements UserDetailsService, UserDetailsPasswordService {

  private final UserRepository users;
  private final UserProfileService profiles;
  private final Clock clock;

  AccountUserDetailsService(UserRepository users, UserProfileService profiles, Clock clock) {
    this.users = users;
    this.profiles = profiles;
    this.clock = clock;
  }

  @Override
  public UserDetails loadUserByUsername(String username) {
    return parse(username)
        .flatMap(users::findByEmail)
        .filter(user -> user.passwordHash().isPresent())
        .map(this::toDetails)
        .orElseThrow(() -> new UsernameNotFoundException("No password account for this email"));
  }

  /** Called by the provider when the stored hash uses outdated parameters or algorithm. */
  @Override
  public UserDetails updatePassword(UserDetails user, String newPassword) {
    AccountUserDetails account = (AccountUserDetails) user;
    profiles.upgradePasswordHash(account.userId(), newPassword);
    return new AccountUserDetails(
        account.userId(), account.getUsername(), newPassword, !account.isAccountNonLocked());
  }

  private AccountUserDetails toDetails(User user) {
    return new AccountUserDetails(
        user.id(),
        user.email().value(),
        user.passwordHash().orElseThrow(),
        user.isLockedAt(clock.instant()));
  }

  private static Optional<EmailAddress> parse(String username) {
    try {
      return Optional.of(new EmailAddress(username));
    } catch (InvalidEmailAddressException notAnEmail) {
      return Optional.empty();
    }
  }
}
