package com.teamboard.apikey.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.membership.domain.Permission;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApiKeyTest {

  private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
  private final ApiKeyCredential credential =
      new ApiKeyCredential("abcdefgh2345", "q".repeat(ApiKeyCredential.SECRET_LENGTH));

  @Test
  void shouldAuthenticateOnlyItsOwnCredential_whileActive() {
    ApiKey key = issue(Optional.empty());
    ApiKeyCredential otherSecret =
        new ApiKeyCredential("abcdefgh2345", "r".repeat(ApiKeyCredential.SECRET_LENGTH));

    assertThat(key.authenticates(credential, NOW)).isTrue();
    assertThat(key.authenticates(otherSecret, NOW)).isFalse();
    assertThat(key.keyHash()).isEqualTo(credential.hash()).doesNotContain(credential.secret());
  }

  @Test
  void shouldStopAuthenticating_atExpiry() {
    ApiKey key = issue(Optional.of(NOW.plusSeconds(60)));

    assertThat(key.statusAt(NOW)).isEqualTo(ApiKeyStatus.ACTIVE);
    assertThat(key.statusAt(NOW.plusSeconds(60))).isEqualTo(ApiKeyStatus.EXPIRED);
    assertThat(key.authenticates(credential, NOW.plusSeconds(60))).isFalse();
  }

  @Test
  void shouldStopAuthenticatingAndKeepTheFirstTime_onceRevoked() {
    ApiKey revoked = issue(Optional.empty()).revoke(NOW.plusSeconds(5));

    assertThat(revoked.statusAt(NOW.plusSeconds(10))).isEqualTo(ApiKeyStatus.REVOKED);
    assertThat(revoked.authenticates(credential, NOW.plusSeconds(10))).isFalse();
    assertThat(revoked.revoke(NOW.plusSeconds(99)).revokedAt()).contains(NOW.plusSeconds(5));
  }

  @Test
  void shouldRecordUsage_atMostOncePerInterval() {
    ApiKey neverUsed = issue(Optional.empty());
    ApiKey justUsed =
        new ApiKey(
            neverUsed.id(),
            neverUsed.orgId(),
            neverUsed.name(),
            neverUsed.prefix(),
            neverUsed.keyHash(),
            neverUsed.scopes(),
            neverUsed.createdBy(),
            neverUsed.createdAt(),
            Optional.of(NOW),
            Optional.empty(),
            Optional.empty());

    assertThat(neverUsed.isUsageStaleAt(NOW)).isTrue();
    assertThat(justUsed.isUsageStaleAt(NOW.plusSeconds(30))).isFalse();
    assertThat(justUsed.isUsageStaleAt(NOW.plus(ApiKey.USAGE_RECORDING_INTERVAL))).isTrue();
    assertThat(justUsed.isUsageStaleAt(NOW.plus(Duration.ofHours(1)))).isTrue();
  }

  private ApiKey issue(Optional<Instant> expiresAt) {
    return ApiKey.issue(
        UUID.randomUUID(),
        UUID.randomUUID(),
        new ApiKeyDefinition("ci", Set.of(Permission.TASK_READ), expiresAt),
        credential,
        UUID.randomUUID(),
        NOW);
  }
}
