package com.teamboard.security.config;

import com.teamboard.apikey.application.ApiKeyAuthenticator;
import com.teamboard.security.apikey.ApiKeyAuthenticationFilter;
import com.teamboard.security.apikey.ApiKeyAuthenticationProvider;
import com.teamboard.security.authentication.ImpersonationAuditFilter;
import com.teamboard.security.jwt.AccessTokenAuthenticationConverter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

/**
 * Chain 2, {@code /api/**}: stateless; a request authenticates with either an access token ({@code
 * Authorization: Bearer}, never a query parameter) or an API key ({@code X-API-Key}), never both.
 * No cookies are read here, so CSRF protection is not needed. What the caller may do is decided per
 * method ({@code @RequireUser}, {@code @RequirePermission}, {@code @RequireSuperAdmin}); this chain
 * only establishes who the caller is, and audits every request made while impersonating.
 */
@Configuration(proxyBeanMethods = false)
public class ApiSecurityConfig {

  @Bean
  @Order(SecurityChainOrder.API)
  public SecurityFilterChain apiSecurityFilterChain(
      HttpSecurity http,
      JwtDecoder jwtDecoder,
      AuthChainDependencies dependencies,
      ProblemDetailAuthenticationEntryPoint entryPoint,
      ApiKeyAuthenticator apiKeys,
      ApplicationEventPublisher events)
      throws Exception {
    ApiKeyAuthenticationFilter apiKeyFilter =
        new ApiKeyAuthenticationFilter(
            new ProviderManager(new ApiKeyAuthenticationProvider(apiKeys)), entryPoint);
    http.securityMatcher("/api/**")
        .cors(cors -> cors.configurationSource(dependencies.cors()))
        .addFilterBefore(apiKeyFilter, BearerTokenAuthenticationFilter.class)
        .addFilterAfter(new ImpersonationAuditFilter(events), AuthorizationFilter.class)
        .oauth2ResourceServer(resourceServer ->
            resourceServer
                .jwt(jwt ->
                    jwt.decoder(jwtDecoder)
                        .jwtAuthenticationConverter(new AccessTokenAuthenticationConverter()))
                .authenticationEntryPoint(entryPoint)
                .accessDeniedHandler(dependencies.accessDeniedHandler()))
        .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated());
    return dependencies.defaults().apply(http, dependencies.headers().forApi()).build();
  }
}
