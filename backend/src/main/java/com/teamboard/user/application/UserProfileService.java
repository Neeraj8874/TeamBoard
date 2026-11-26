package com.teamboard.user.application;

import com.teamboard.user.domain.User;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read and maintain a user's own account data. */
@Service
public class UserProfileService {

  private final UserRepository users;
  private final UserDirectory directory;

  public UserProfileService(UserRepository users, UserDirectory directory) {
    this.users = users;
    this.directory = directory;
  }

  /** The signed-in user's profile. */
  @Transactional(readOnly = true)
  public UserProfile profileOf(UUID userId) {
    User user = users.findById(userId).orElseThrow(UserNotFoundException::new);
    return new UserProfile(
        user.id(),
        user.email().value(),
        user.name(),
        user.isEmailVerified(),
        user.hasPassword(),
        user.isMfaEnabled(),
        directory.isSuperAdmin(user.id()));
  }

  /**
   * Stores a re-encoded password hash. Called after a successful login when the stored hash uses
   * outdated parameters or algorithm, so hashes upgrade transparently as users sign in.
   */
  @Transactional
  public void upgradePasswordHash(UUID userId, String upgradedHash) {
    users
        .findByIdForUpdate(userId)
        .map(user -> user.changePassword(upgradedHash))
        .ifPresent(users::update);
  }
}
