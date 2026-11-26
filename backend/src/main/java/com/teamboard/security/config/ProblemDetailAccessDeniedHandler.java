package com.teamboard.security.config;

import com.teamboard.common.api.ProblemDetailFactory;
import com.teamboard.common.api.ProblemDetailResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

/**
 * Answers authenticated-but-unauthorised requests with a 403 problem. It never names the missing
 * permission, so callers cannot enumerate the permission model. CSRF and origin rejections get
 * their own code so a client can tell "fetch a CSRF token" apart from "not allowed".
 */
@Component
public class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

  private final ProblemDetailFactory problems;
  private final ProblemDetailResponseWriter writer;

  public ProblemDetailAccessDeniedHandler(
      ProblemDetailFactory problems, ProblemDetailResponseWriter writer) {
    this.problems = problems;
    this.writer = writer;
  }

  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException {
    if (accessDeniedException instanceof CsrfException) {
      writer.write(
          response,
          problems.create(
              HttpStatus.FORBIDDEN,
              "csrf-rejected",
              "The request was rejected: missing or invalid CSRF token, or untrusted origin."));
      return;
    }
    writer.write(
        response,
        problems.create(
            HttpStatus.FORBIDDEN,
            "access-denied",
            "You do not have permission to perform this action."));
  }
}
