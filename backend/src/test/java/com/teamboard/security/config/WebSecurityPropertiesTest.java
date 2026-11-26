package com.teamboard.security.config;

import static com.teamboard.support.BeanValidation.violationsOf;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebSecurityPropertiesTest {

  @Test
  void shouldAcceptExactOrigins() {
    WebSecurityProperties properties =
        new WebSecurityProperties(
            true, List.of("https://app.teamboard.example", "http://localhost:5173"));

    assertThat(violationsOf(properties)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "*",
        "https://*.example.com",
        "https://app.example.com/",
        "https://app.example.com/path",
        "null",
        "javascript:alert(1)"
      })
  void shouldRejectWildcardsPathsAndNonHttpOrigins(String origin) {
    WebSecurityProperties properties = new WebSecurityProperties(true, List.of(origin));

    assertThat(violationsOf(properties)).anyMatch(v -> v.startsWith("allowedOrigins"));
  }

  @Test
  void shouldReject_whenNoOriginConfigured() {
    assertThat(violationsOf(new WebSecurityProperties(true, null)))
        .anyMatch(v -> v.startsWith("allowedOrigins"));
  }
}
