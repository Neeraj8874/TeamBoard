package com.teamboard.security.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Origin check for the auth chain, in front of the CSRF token check (defence in depth, OWASP CSRF
 * cheat sheet "verifying origin with standard headers").
 *
 * <ul>
 *   <li>Cookie-authenticated endpoints (refresh) require an {@code Origin} header from the
 *       allow-list. Browsers always send it on {@code POST}, so a missing header means a
 *       non-browser client or a stripped request, and neither should be spending a browser cookie.
 *   <li>Other state-changing auth endpoints reject a <em>present</em> but untrusted origin, and
 *       accept a missing one (scripts and tests post credentials directly; there is no ambient
 *       credential to abuse).
 * </ul>
 */
public class OriginVerificationFilter extends OncePerRequestFilter {

  private static final Set<String> SAFE_METHODS =
      Set.of(HttpMethod.GET.name(), HttpMethod.HEAD.name(), HttpMethod.OPTIONS.name());

  private final Set<String> allowedOrigins;
  private final RequestMatcher originRequired;
  private final AccessDeniedHandler accessDeniedHandler;

  public OriginVerificationFilter(
      List<String> allowedOrigins,
      RequestMatcher originRequired,
      AccessDeniedHandler accessDeniedHandler) {
    this.allowedOrigins = Set.copyOf(allowedOrigins);
    this.originRequired = originRequired;
    this.accessDeniedHandler = accessDeniedHandler;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (isTrusted(request)) {
      chain.doFilter(request, response);
      return;
    }
    accessDeniedHandler.handle(request, response, new UntrustedOriginException());
  }

  private boolean isTrusted(HttpServletRequest request) {
    if (SAFE_METHODS.contains(request.getMethod())) {
      return true;
    }
    String origin = request.getHeader(HttpHeaders.ORIGIN);
    if (origin == null) {
      return !originRequired.matches(request);
    }
    return allowedOrigins.contains(origin);
  }
}
