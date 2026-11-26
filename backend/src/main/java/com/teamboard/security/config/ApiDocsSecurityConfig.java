package com.teamboard.security.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Serves the OpenAPI document and Swagger UI read-only, and only when springdoc is explicitly
 * enabled (the {@code dev} profile). Without this chain the paths fall through to the deny-all
 * catch-all, so production exposes no API map even if springdoc were switched on by mistake without
 * this property.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class ApiDocsSecurityConfig {

  private static final String[] API_DOCS_PATHS = {
    "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"
  };

  @Bean
  @Order(SecurityChainOrder.API_DOCS)
  public SecurityFilterChain apiDocsSecurityFilterChain(
      HttpSecurity http, StatelessChainDefaults defaults, SecurityHeadersPolicy headers)
      throws Exception {
    http.securityMatcher(API_DOCS_PATHS)
        .authorizeHttpRequests(authorize ->
            authorize
                .requestMatchers(HttpMethod.GET, API_DOCS_PATHS)
                .permitAll()
                .anyRequest()
                .denyAll());
    return defaults.apply(http, headers.forApiDocs()).build();
  }
}
