package com.teamboard.security.config;

import java.time.Duration;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * CORS from the exact-origin allow-list in {@link WebSecurityProperties}. Never {@code *}.
 *
 * <p>Credentials (cookies) are allowed cross-origin only on {@code /api/auth/**}, where the refresh
 * cookie lives. The rest of the API authenticates with a bearer header and gets no credentials.
 */
@Configuration(proxyBeanMethods = false)
public class CorsConfig {

  static final String CSRF_HEADER = "X-XSRF-TOKEN";
  static final String REQUEST_ID_HEADER = "X-Request-Id";
  private static final Duration PREFLIGHT_CACHE = Duration.ofHours(1);
  private static final List<String> EXPOSED_HEADERS =
      List.of(
          "RateLimit-Limit",
          "RateLimit-Remaining",
          "RateLimit-Reset",
          HttpHeaders.RETRY_AFTER,
          REQUEST_ID_HEADER,
          HttpHeaders.LOCATION,
          HttpHeaders.ETAG);

  @Bean
  public UrlBasedCorsConfigurationSource corsConfigurationSource(WebSecurityProperties properties) {
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    // Registration order matters: the first matching pattern wins.
    source.registerCorsConfiguration(AuthEndpoints.ALL, authChain(properties.allowedOrigins()));
    source.registerCorsConfiguration("/api/**", apiChain(properties.allowedOrigins()));
    return source;
  }

  private static CorsConfiguration authChain(List<String> origins) {
    CorsConfiguration cors = base(origins);
    cors.setAllowedMethods(List.of("GET", "POST"));
    cors.setAllowedHeaders(List.of(HttpHeaders.CONTENT_TYPE, CSRF_HEADER, REQUEST_ID_HEADER));
    cors.setAllowCredentials(true);
    return cors;
  }

  private static CorsConfiguration apiChain(List<String> origins) {
    CorsConfiguration cors = base(origins);
    cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
    cors.setAllowedHeaders(
        List.of(
            HttpHeaders.AUTHORIZATION,
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.IF_MATCH,
            REQUEST_ID_HEADER));
    cors.setAllowCredentials(false);
    return cors;
  }

  private static CorsConfiguration base(List<String> origins) {
    CorsConfiguration cors = new CorsConfiguration();
    cors.setAllowedOrigins(origins);
    cors.setExposedHeaders(EXPOSED_HEADERS);
    cors.setMaxAge(PREFLIGHT_CACHE);
    return cors;
  }
}
