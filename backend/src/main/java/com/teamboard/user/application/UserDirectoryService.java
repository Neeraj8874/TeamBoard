package com.teamboard.user.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Platform-wide account queries. Callers are authorized as super-admins, except {@link
 * #isSuperAdmin}, which <em>is</em> that authorization check (read from the database on every call,
 * never from a token or cache, so revoking the flag takes effect immediately).
 */
@Service
public class UserDirectoryService {

  private final UserDirectory directory;

  public UserDirectoryService(UserDirectory directory) {
    this.directory = directory;
  }

  @Transactional(readOnly = true)
  public boolean isSuperAdmin(UUID userId) {
    return directory.isSuperAdmin(userId);
  }

  @Transactional(readOnly = true)
  public UserSummary get(UUID userId) {
    return directory.findSummary(userId).orElseThrow(UserNotFoundException::new);
  }

  @Transactional(readOnly = true)
  public Optional<UserSummary> find(UUID userId) {
    return directory.findSummary(userId);
  }

  @Transactional(readOnly = true)
  public Page<UserSummary> search(String emailFragment, Pageable pageable) {
    return directory.search(emailFragment, pageable);
  }
}
