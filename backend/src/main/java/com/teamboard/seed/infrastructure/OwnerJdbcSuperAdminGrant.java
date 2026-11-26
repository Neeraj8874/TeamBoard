package com.teamboard.seed.infrastructure;

import com.teamboard.seed.application.SuperAdminGrant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Grants the super-admin flag as the schema owner (Flyway's credentials), exactly as the DBA
 * procedure in docs/DEPLOYMENT.md does. Dev-only: the runtime role cannot write the flag.
 */
class OwnerJdbcSuperAdminGrant implements SuperAdminGrant {

  private final String url;
  private final String user;
  private final String password;

  OwnerJdbcSuperAdminGrant(String url, String user, String password) {
    this.url = url;
    this.user = user;
    this.password = password;
  }

  @Override
  public void grant(String email) {
    try (SingleConnectionDataSource owner =
        new SingleConnectionDataSource(url, user, password, true)) {
      new JdbcTemplate(owner)
          .update(
              "update users set is_super_admin = true where email = ? and deleted_at is null",
              email);
    }
  }
}
