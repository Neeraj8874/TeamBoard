package com.teamboard.security.apikey;

import com.teamboard.security.authentication.ApiKeyAuthenticationToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates {@code X-API-Key: tb_live_...} requests in the {@code /api/**} chain, alongside the
 * JWT resource server. A request without the header passes through untouched.
 *
 * <p>A separate header rather than {@code Authorization: Bearer} keeps the two credential types
 * from ever being confused by the bearer-token parser. Sending both is rejected (401): which
 * identity should win is ambiguous, and ambiguity in authentication is a vulnerability.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

  public static final String HEADER = "X-API-Key";

  private final AuthenticationManager authenticationManager;
  private final AuthenticationEntryPoint entryPoint;
  private final SecurityContextHolderStrategy contexts =
      SecurityContextHolder.getContextHolderStrategy();

  public ApiKeyAuthenticationFilter(
      AuthenticationManager authenticationManager, AuthenticationEntryPoint entryPoint) {
    this.authenticationManager = authenticationManager;
    this.entryPoint = entryPoint;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String presented = request.getHeader(HEADER);
    if (presented == null || authenticated(request, response, presented)) {
      chain.doFilter(request, response);
    }
  }

  /** Authenticates the key; on failure answers 401 and returns false (the chain stops). */
  private boolean authenticated(
      HttpServletRequest request, HttpServletResponse response, String presented)
      throws IOException, ServletException {
    try {
      authenticate(request, presented);
      return true;
    } catch (AuthenticationException failed) {
      contexts.clearContext();
      entryPoint.commence(request, response, failed);
      return false;
    }
  }

  private void authenticate(HttpServletRequest request, String presented) {
    if (request.getHeader(HttpHeaders.AUTHORIZATION) != null) {
      throw new BadCredentialsException("Both an API key and an Authorization header were sent");
    }
    Authentication result =
        authenticationManager.authenticate(ApiKeyAuthenticationToken.unverified(presented));
    SecurityContext context = contexts.createEmptyContext();
    context.setAuthentication(result);
    contexts.setContext(context);
  }
}
