package com.teamboard.security.authentication;

import com.teamboard.admin.application.ImpersonatedRequestEvent;
import com.teamboard.common.tenant.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Audits every request made with an impersonation token, reads and denied attempts included, as
 * {@code IMPERSONATED_REQUEST} with the method, path and final status. Business events raised
 * during the request (a task deleted, a role changed) are audited separately and also carry the
 * impersonator. Runs innermost in the {@code /api/**} chain, so the security context and the
 * authorized org are still bound when the request completes.
 */
public class ImpersonationAuditFilter extends OncePerRequestFilter {

  static final int MAX_PATH_LENGTH = 512;
  static final int STATUS_UNKNOWN = 0;

  private final ApplicationEventPublisher events;

  public ImpersonationAuditFilter(ApplicationEventPublisher events) {
    this.events = events;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    boolean completed = false;
    try {
      chain.doFilter(request, response);
      completed = true;
    } finally {
      Authentication caller = SecurityContextHolder.getContext().getAuthentication();
      if (caller instanceof AuthenticatedUserToken token && token.isImpersonation()) {
        events.publishEvent(
            new ImpersonatedRequestEvent(
                TenantContext.currentOrgId(),
                request.getMethod(),
                truncate(request.getRequestURI()),
                completed ? response.getStatus() : STATUS_UNKNOWN));
      }
    }
  }

  private static String truncate(String path) {
    return path.length() > MAX_PATH_LENGTH ? path.substring(0, MAX_PATH_LENGTH) : path;
  }
}
