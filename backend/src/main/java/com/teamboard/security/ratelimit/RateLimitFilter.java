package com.teamboard.security.ratelimit;

import com.teamboard.common.api.ProblemDetailFactory;
import com.teamboard.common.api.ProblemDetailResponseWriter;
import com.teamboard.common.web.ClientContextArgumentResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-IP rate limit for endpoints that are filters rather than controllers (the OAuth redirect and
 * callback), where {@link RateLimited} cannot apply. Same headers and 429 problem as the
 * interceptor.
 */
public class RateLimitFilter extends OncePerRequestFilter {

  private final RateLimiter rateLimiter;
  private final RateLimitPolicy policy;
  private final ProblemDetailFactory problems;
  private final ProblemDetailResponseWriter writer;

  public RateLimitFilter(
      RateLimiter rateLimiter,
      RateLimitPolicy policy,
      ProblemDetailFactory problems,
      ProblemDetailResponseWriter writer) {
    super();
    this.rateLimiter = rateLimiter;
    this.policy = policy;
    this.problems = problems;
    this.writer = writer;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String clientIp = ClientContextArgumentResolver.from(request).ipAddress();
    RateLimitDecision decision = rateLimiter.consume(policy, clientIp);
    RateLimitHeaders.write(response, decision);
    if (decision.allowed()) {
      chain.doFilter(request, response);
      return;
    }
    response.setHeader(
        HttpHeaders.RETRY_AFTER,
        Long.toString(Math.max(1L, RateLimitHeaders.ceilSeconds(decision.retryAfter()))));
    writer.write(
        response,
        problems.create(
            HttpStatus.TOO_MANY_REQUESTS,
            RateLimitExceededException.CODE,
            RateLimitExceededException.MESSAGE));
  }
}
