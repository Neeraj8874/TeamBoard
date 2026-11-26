package com.teamboard.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;

class LogMaskingConvertersTest {

  private final Logger logger = new LoggerContext().getLogger("test");

  @Test
  void shouldMaskFormattedMessageArguments() {
    LoggingEvent event =
        new LoggingEvent(
            "fqcn", logger, Level.INFO, "login body {}", null, new Object[] {"password=Pa55w0rd!"});

    String rendered = new MaskedMessageConverter().convert(event);

    assertThat(rendered).doesNotContain("Pa55w0rd!").contains(SensitiveDataMasker.REDACTED);
  }

  @Test
  void shouldMaskSecretsInsideExceptionMessages() {
    MaskedThrowableConverter converter = new MaskedThrowableConverter();
    converter.start();
    IllegalArgumentException failure =
        new IllegalArgumentException("bad token=eyJhbGciOi.eyJzdWIiOi.sig");
    LoggingEvent event = new LoggingEvent("fqcn", logger, Level.ERROR, "boom", failure, null);

    String rendered = converter.convert(event);

    assertThat(rendered).doesNotContain("eyJhbGciOi.eyJzdWIiOi").contains("IllegalArgument");
  }

  @Test
  void shouldMaskJsonStringValuesAndSkipCleanOnes() {
    SensitiveValueMasker masker = new SensitiveValueMasker();

    assertThat(masker.mask(null, "secret=abc123"))
        .isEqualTo("secret=" + SensitiveDataMasker.REDACTED);
    assertThat(masker.mask(null, "plain message")).isNull();
    assertThat(masker.mask(null, 42)).isNull();
  }
}
