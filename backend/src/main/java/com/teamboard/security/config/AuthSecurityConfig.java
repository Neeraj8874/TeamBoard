package com.teamboard.security.config;

import com.teamboard.auth.application.AuthProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Chain 1, {@code /api/auth/**}: unauthenticated endpoints (signup, login, second factor, email
 * links, OAuth handoff) and the two cookie-authenticated endpoints, refresh and OAuth exchange.
 *
 * <p>Cookies are ambient credentials, so both cookie endpoints are protected against CSRF twice: an
 * {@code Origin} allow-list check, then a double-submit token ({@code CookieCsrfTokenRepository};
 * the SPA reads the token from {@code GET /api/auth/csrf} and echoes it in {@code X-XSRF-TOKEN}).
 * {@code SameSite=Strict} on both cookies is a third layer. Every path not listed here is denied,
 * even under {@code /api/auth}. See ADR-0009.
 */
@Configuration(proxyBeanMethods = false)
public class AuthSecurityConfig {

  static final String CSRF_COOKIE_NAME = "XSRF-TOKEN";

  @Bean
  @Order(SecurityChainOrder.AUTH)
  public SecurityFilterChain authSecurityFilterChain(
      HttpSecurity http, AuthChainDependencies dependencies) throws Exception {
    http.securityMatcher(AuthEndpoints.ALL)
        .cors(cors -> cors.configurationSource(dependencies.cors()))
        .csrf(csrf ->
            csrf.csrfTokenRepository(csrfTokenRepository(dependencies.authProperties()))
                .requireCsrfProtectionMatcher(cookieAuthenticated()))
        .addFilterBefore(originFilter(dependencies), CsrfFilter.class)
        .authorizeHttpRequests(authorize ->
            authorize
                .requestMatchers(HttpMethod.GET, AuthEndpoints.PUBLIC_GETS)
                .permitAll()
                .requestMatchers(HttpMethod.POST, AuthEndpoints.PUBLIC_POSTS)
                .permitAll()
                .anyRequest()
                .denyAll());
    return dependencies.defaults().applyExceptCsrf(http, dependencies.headers().forApi()).build();
  }

  private static OriginVerificationFilter originFilter(AuthChainDependencies dependencies) {
    return new OriginVerificationFilter(
        dependencies.webSecurity().allowedOrigins(),
        cookieAuthenticated(),
        dependencies.accessDeniedHandler());
  }

  private static RequestMatcher cookieAuthenticated() {
    return new OrRequestMatcher(
        java.util.Arrays.stream(AuthEndpoints.COOKIE_AUTHENTICATED)
            .map(path ->
                (RequestMatcher)
                    PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, path))
            .toList());
  }

  /**
   * The CSRF cookie mirrors the refresh cookie: HttpOnly (the SPA gets the token from the response
   * body, so script access is unnecessary), {@code SameSite=Strict}, scoped to {@code /api/auth}.
   */
  static CookieCsrfTokenRepository csrfTokenRepository(AuthProperties authProperties) {
    CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
    repository.setCookieName(CSRF_COOKIE_NAME);
    repository.setHeaderName(CorsConfig.CSRF_HEADER);
    repository.setCookiePath(AuthEndpoints.BASE);
    repository.setCookieCustomizer(cookie ->
        cookie
            .httpOnly(true)
            .secure(authProperties.refreshToken().secureCookie())
            .sameSite("Strict"));
    return repository;
  }
}
