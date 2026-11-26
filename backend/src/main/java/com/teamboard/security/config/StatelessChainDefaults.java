package com.teamboard.security.config;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.stereotype.Component;

/**
 * Settings shared by every filter chain: no HTTP session, no form login or HTTP Basic,
 * ProblemDetail errors and the security headers.
 *
 * <p>{@link #apply} also disables CSRF protection, which is correct <em>only</em> for chains with
 * no ambient credentials (no session, no auth cookie). A chain that reads a cookie uses {@link
 * #applyExceptCsrf} and configures CSRF itself.
 */
@Component
public class StatelessChainDefaults {

  private final ProblemDetailAuthenticationEntryPoint authenticationEntryPoint;
  private final ProblemDetailAccessDeniedHandler accessDeniedHandler;

  public StatelessChainDefaults(
      ProblemDetailAuthenticationEntryPoint authenticationEntryPoint,
      ProblemDetailAccessDeniedHandler accessDeniedHandler) {
    this.authenticationEntryPoint = authenticationEntryPoint;
    this.accessDeniedHandler = accessDeniedHandler;
  }

  /** For token-only chains: everything in {@link #applyExceptCsrf}, plus CSRF disabled. */
  public HttpSecurity apply(HttpSecurity http, Customizer<HeadersConfigurer<HttpSecurity>> headers)
      throws Exception {
    return applyExceptCsrf(http, headers).csrf(AbstractHttpConfigurer::disable);
  }

  /** Stateless sessions, ProblemDetail errors and the given headers; CSRF left to the caller. */
  public HttpSecurity applyExceptCsrf(
      HttpSecurity http, Customizer<HeadersConfigurer<HttpSecurity>> headers) throws Exception {
    return http.sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .anonymous(Customizer.withDefaults())
        .headers(headers)
        .exceptionHandling(errors ->
            errors
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler));
  }
}
