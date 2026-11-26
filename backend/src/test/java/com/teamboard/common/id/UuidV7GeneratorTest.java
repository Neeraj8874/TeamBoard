package com.teamboard.common.id;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class UuidV7GeneratorTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:15:30.123Z");

  @Test
  void shouldProduceVersion7RfcVariantIds() {
    UUID id = new UuidV7Generator(Clock.fixed(NOW, ZoneOffset.UTC)).newId();

    assertThat(id.version()).isEqualTo(7);
    assertThat(id.variant()).isEqualTo(2);
  }

  @Test
  void shouldEmbedTheMillisecondTimestamp() {
    UUID id = new UuidV7Generator(Clock.fixed(NOW, ZoneOffset.UTC)).newId();

    assertThat(id.getMostSignificantBits() >>> 16).isEqualTo(NOW.toEpochMilli());
  }

  @Test
  void shouldSortByCreationTime_acrossMilliseconds() {
    UUID earlier = new UuidV7Generator(Clock.fixed(NOW, ZoneOffset.UTC)).newId();
    UUID later = new UuidV7Generator(Clock.fixed(NOW.plusMillis(1), ZoneOffset.UTC)).newId();

    assertThat(later.toString()).isGreaterThan(earlier.toString());
  }

  @Test
  void shouldNotRepeat_withinTheSameMillisecond() {
    UuidV7Generator generator = new UuidV7Generator(Clock.fixed(NOW, ZoneOffset.UTC));
    Set<UUID> ids = new HashSet<>();

    IntStream.range(0, 10_000).forEach(i -> ids.add(generator.newId()));

    assertThat(ids).hasSize(10_000);
  }
}
