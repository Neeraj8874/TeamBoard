package com.teamboard.user.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Read-only, platform-wide view of accounts, for super-admins. Soft-deleted users are invisible.
 */
public interface UserDirectory {

  /** Whether {@code userId} is a live account with the super-admin flag. */
  boolean isSuperAdmin(UUID userId);

  Optional<UserSummary> findSummary(UUID userId);

  /** Accounts whose email contains {@code emailFragment} (case-insensitive), by email. */
  Page<UserSummary> search(String emailFragment, Pageable pageable);
}
