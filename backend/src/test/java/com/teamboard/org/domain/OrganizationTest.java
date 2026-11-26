package com.teamboard.org.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.project.domain.Project;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrganizationTest {

  @Test
  void shouldDeriveUrlSafeSlugs() {
    assertThat(Organization.slugOf("  Acme Rockets & Co.  ")).isEqualTo("acme-rockets-co");
    assertThat(Organization.slugOf("🚀🚀")).isEqualTo("org");
    assertThat(Organization.slugOf("x".repeat(100))).hasSize(Organization.MAX_SLUG_BASE_LENGTH);
  }

  @Test
  void shouldKeepSlugAndOwner_whenRenamed() {
    Organization org =
        Organization.create(UUID.randomUUID(), "Old", UUID.randomUUID(), Instant.now(), "abc123");

    Organization renamed = org.rename(" New ");

    assertThat(renamed.name()).isEqualTo("New");
    assertThat(renamed.slug()).isEqualTo("old-abc123");
    assertThat(renamed.ownerId()).isEqualTo(org.ownerId());
  }

  @Test
  void shouldArchiveOnce_andUnarchive() {
    Instant first = Instant.parse("2026-01-01T00:00:00Z");
    Project project =
        Project.create(UUID.randomUUID(), UUID.randomUUID(), "P", "", UUID.randomUUID(), first);

    Project archived =
        project.edit("P", "", true, first).edit("P2", "d", true, first.plusSeconds(60));

    assertThat(archived.archivedAt()).contains(first);
    assertThat(archived.edit("P2", "d", false, first).isArchived()).isFalse();
  }
}
