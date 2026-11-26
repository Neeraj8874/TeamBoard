package com.teamboard.security.ratelimit;

import com.teamboard.common.web.ClientContextArgumentResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Enforces {@link RateLimited} on controller methods, keyed by client IP. It runs after the
 * security filter chain (so CSRF and origin checks happen first) and before argument binding (so a
 * flood of requests never reaches password hashing).
 */
public class RateLimitInterceptor implements HandlerInterceptor {

  private final RateLimiter rateLimiter;

  public RateLimitInterceptor(RateLimiter rateLimiter) {
    this.rateLimiter = rateLimiter;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!(handler instanceof HandlerMethod method)) {
      return true;
    }
    RateLimited rateLimited = method.getMethodAnnotation(RateLimited.class);
    if (rateLimited == null) {
      return true;
    }
    String clientIp = ClientContextArgumentResolver.from(request).ipAddress();
    RateLimitDecision decision = rateLimiter.consume(rateLimited.value(), clientIp);
    RateLimitHeaders.write(response, decision);
    if (!decision.allowed()) {
      throw new RateLimitExceededException(decision.retryAfter());
    }
    return true;
  }
}
