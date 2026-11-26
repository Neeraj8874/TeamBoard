package com.teamboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class TeamBoardApplicationIT extends AbstractIntegrationTest {

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void shouldConnectAsNonOwnerRuntimeRole() {
    String currentUser = jdbcTemplate.queryForObject("SELECT current_user", String.class);

    assertThat(currentUser).isEqualTo(APP_USER);
  }

  @Test
  void shouldUseRuntimeRoleThatCannotBypassRowLevelSecurity() {
    Boolean privileged =
        jdbcTemplate.queryForObject(
            "SELECT rolsuper OR rolbypassrls FROM pg_roles WHERE rolname = current_user",
            Boolean.class);

    assertThat(privileged).isFalse();
  }

  @Test
  void shouldApplyBaselineMigrationAsOwner() {
    JdbcTemplate owner =
        new JdbcTemplate(
            new DriverManagerDataSource(POSTGRES.getJdbcUrl(), OWNER_USER, OWNER_PASSWORD));

    String installedBy =
        owner.queryForObject(
            "SELECT installed_by FROM flyway_schema_history WHERE version = '1'", String.class);

    assertThat(installedBy).isEqualTo(OWNER_USER);
  }

  @Test
  void shouldForbidRuntimeRoleFromCreatingObjects() {
    assertThatThrownBy(() -> jdbcTemplate.execute("CREATE TABLE sneaky (id int)"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
  }

  @Test
  void shouldHideMigrationHistoryFromRuntimeRole() {
    assertThatThrownBy(() -> jdbcTemplate.queryForList("SELECT * FROM flyway_schema_history"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
  }
}
