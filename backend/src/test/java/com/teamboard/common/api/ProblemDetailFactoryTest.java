package com.teamboard.common.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.common.web.RequestIdFilter;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

class ProblemDetailFactoryTest {

  private static final Instant NOW = Instant.parse("2026-03-04T05:06:07Z");

  private final ProblemDetailFactory factory =
      new ProblemDetailFactory(Clock.fixed(NOW, ZoneOffset.UTC));

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void shouldIncludeTypeStatusDetailAndTimestamp() {
    ProblemDetail problem = factory.create(HttpStatus.CONFLICT, "duplicate-email", "Taken.");

    assertThat(problem.getStatus()).isEqualTo(409);
    assertThat(problem.getType()).isEqualTo(URI.create("urn:teamboard:problem:duplicate-email"));
    assertThat(problem.getDetail()).isEqualTo("Taken.");
    assertThat(problem.getProperties())
        .containsEntry(ProblemDetailFactory.TIMESTAMP_PROPERTY, NOW.toString());
  }

  @Test
  void shouldIncludeRequestId_whenPresentInMdc() {
    MDC.put(RequestIdFilter.MDC_KEY, "req-12345678");

    ProblemDetail problem = factory.create(HttpStatus.BAD_REQUEST, "x", "y");

    assertThat(problem.getProperties())
        .containsEntry(ProblemDetailFactory.REQUEST_ID_PROPERTY, "req-12345678");
  }

  @Test
  void shouldOmitRequestId_whenMdcIsEmpty() {
    ProblemDetail problem = factory.create(HttpStatus.BAD_REQUEST, "x", "y");

    assertThat(problem.getProperties()).doesNotContainKey(ProblemDetailFactory.REQUEST_ID_PROPERTY);
  }
}
