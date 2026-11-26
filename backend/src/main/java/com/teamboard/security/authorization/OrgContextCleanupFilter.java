package com.teamboard.security.authorization;

import com.teamboard.common.tenant.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Guarantees every request starts and ends without a tenant or actor bound, so a thread can never
 * carry one request's org into another.
 */
public class OrgContextCleanupFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    clear();
    try {
      chain.doFilter(request, response);
    } finally {
      clear();
    }
  }

  private static void clear() {
    TenantContext.clear();
    CurrentActor.clear();
  }
}
