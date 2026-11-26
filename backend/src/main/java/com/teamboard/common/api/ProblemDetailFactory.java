package com.teamboard.common.api;

import com.teamboard.common.web.RequestIdFilter;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * Builds RFC 7807 problems with a consistent shape for MVC handlers and security filters alike.
 *
 * <p>Every problem carries a stable {@code type} URN derived from a code, the request ID (so a
 * user-reported error can be traced to logs) and a timestamp. Nothing else is added: in particular
 * no exception class names or stack traces ever reach the client.
 */
@Component
public class ProblemDetailFactory {

  static final String TYPE_PREFIX = "urn:teamboard:problem:";
  static final String REQUEST_ID_PROPERTY = "requestId";
  static final String TIMESTAMP_PROPERTY = "timestamp";

  private final Clock clock;

  public ProblemDetailFactory(Clock clock) {
    this.clock = clock;
  }

  /** Creates a problem with the given status, stable code and client-safe detail. */
  public ProblemDetail create(HttpStatus status, String code, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    return enrich(problem, code);
  }

  /** Adds TeamBoard's standard fields to a problem created elsewhere (e.g. by Spring MVC). */
  public ProblemDetail enrich(ProblemDetail problem, String code) {
    problem.setType(URI.create(TYPE_PREFIX + code));
    problem.setProperty(TIMESTAMP_PROPERTY, Instant.now(clock).toString());
    String requestId = MDC.get(RequestIdFilter.MDC_KEY);
    if (requestId != null) {
      problem.setProperty(REQUEST_ID_PROPERTY, requestId);
    }
    return problem;
  }
}
