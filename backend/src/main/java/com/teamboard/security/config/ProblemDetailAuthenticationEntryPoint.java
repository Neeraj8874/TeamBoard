package com.teamboard.security.config;

import com.teamboard.common.api.ProblemDetailFactory;
import com.teamboard.common.api.ProblemDetailResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Answers unauthenticated requests with a 401 problem.
 *
 * <p>The detail is deliberately generic: telling the caller <em>why</em> authentication failed
 * (expired vs. bad signature vs. revoked session) helps attackers probe the token validator. The
 * specific reason is logged server-side by the authentication layer.
 */
@Component
public class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

  static final String WWW_AUTHENTICATE_VALUE = "Bearer realm=\"teamboard\"";

  private final ProblemDetailFactory problems;
  private final ProblemDetailResponseWriter writer;

  public ProblemDetailAuthenticationEntryPoint(
      ProblemDetailFactory problems, ProblemDetailResponseWriter writer) {
    this.problems = problems;
    this.writer = writer;
  }

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException {
    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, WWW_AUTHENTICATE_VALUE);
    writer.write(
        response,
        problems.create(
            HttpStatus.UNAUTHORIZED,
            "unauthenticated",
            "Authentication is required to access this resource."));
  }
}
