package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.AccountPrincipal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The view of a user that {@code DaoAuthenticationProvider} checks. Carries no authorities: login
 * proves identity only, and org roles are resolved per request elsewhere.
 */
final class AccountUserDetails implements UserDetails, CredentialsContainer, AccountPrincipal {

  private static final long serialVersionUID = 1L;

  private final UUID userId;
  private final String email;
  private final boolean locked;
  private String passwordHash;

  AccountUserDetails(UUID userId, String email, String passwordHash, boolean locked) {
    this.userId = userId;
    this.email = email;
    this.passwordHash = passwordHash;
    this.locked = locked;
  }

  @Override
  public UUID userId() {
    return userId;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of();
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return email;
  }

  @Override
  public boolean isAccountNonLocked() {
    return !locked;
  }

  /** Spring Security calls this after authentication so the hash does not linger in memory. */
  @Override
  @SuppressWarnings("PMD.NullAssignment") // Dropping the reference is the whole point.
  public void eraseCredentials() {
    passwordHash = null;
  }

  @Override
  public String toString() {
    return "AccountUserDetails[userId=" + userId + "]";
  }
}
