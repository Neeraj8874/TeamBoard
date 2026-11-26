package com.teamboard.user.infrastructure;

import com.teamboard.user.application.UserDirectory;
import com.teamboard.user.application.UserSummary;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
class UserDirectoryAdapter implements UserDirectory {

  private static final String ESCAPE = "\\";

  private final UserJpaRepository jpa;

  UserDirectoryAdapter(UserJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public boolean isSuperAdmin(UUID userId) {
    return jpa.findSuperAdminFlag(userId).orElse(false);
  }

  @Override
  public Optional<UserSummary> findSummary(UUID userId) {
    return jpa.findActiveById(userId).map(UserDirectoryAdapter::toSummary);
  }

  @Override
  public Page<UserSummary> search(String emailFragment, Pageable pageable) {
    Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    return jpa.searchActiveByEmail(containsPattern(emailFragment), unsorted)
        .map(UserDirectoryAdapter::toSummary);
  }

  /** Emails are stored lower-case; LIKE wildcards in the input are matched literally. */
  static String containsPattern(String fragment) {
    String literal =
        fragment
            .toLowerCase(Locale.ROOT)
            .replace(ESCAPE, ESCAPE + ESCAPE)
            .replace("%", ESCAPE + "%")
            .replace("_", ESCAPE + "_");
    return "%" + literal + "%";
  }

  private static UserSummary toSummary(UserEntity entity) {
    return new UserSummary(
        entity.getId(),
        entity.getEmail(),
        entity.getName(),
        entity.getEmailVerifiedAt() != null,
        entity.isMfaEnabled(),
        entity.isSuperAdmin(),
        Optional.ofNullable(entity.getLockedUntil()),
        entity.getCreatedAt());
  }
}
