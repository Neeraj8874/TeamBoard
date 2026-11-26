package com.teamboard.common.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * Writes a {@link ProblemDetail} directly to a servlet response.
 *
 * <p>Needed by components that run before the DispatcherServlet (security entry points,
 * access-denied handlers, rate-limit filters), where {@code @RestControllerAdvice} cannot help.
 */
@Component
public class ProblemDetailResponseWriter {

  private final ObjectMapper objectMapper;

  public ProblemDetailResponseWriter(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  /** Serialises {@code problem} as {@code application/problem+json} with its status code. */
  public void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
    response.setStatus(problem.getStatus());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    objectMapper.writeValue(response.getOutputStream(), problem);
  }
}
