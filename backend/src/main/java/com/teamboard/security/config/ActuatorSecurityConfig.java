package com.teamboard.security.config;

import com.teamboard.security.authorization.SuperAdminAuthorizationManager;
import com.teamboard.security.jwt.AccessTokenAuthenticationConverter;
import com.teamboard.user.application.UserDirectoryService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.info.InfoEndpoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Actuator: {@code health} and {@code info} are public for load balancers and orchestrators. Every
 * other exposed endpoint requires a platform super-admin with an ordinary access token (not
 * impersonating, never an API key), checked against the database on each request (ADR-0004,
 * ADR-0022).
 */
@Configuration(proxyBeanMethods = false)
public class ActuatorSecurityConfig {

  @Bean
  @Order(SecurityChainOrder.ACTUATOR)
  public SecurityFilterChain actuatorSecurityFilterChain(
      HttpSecurity http,
      StatelessChainDefaults defaults,
      SecurityHeadersPolicy headers,
      JwtDecoder jwtDecoder,
      ProblemDetailAuthenticationEntryPoint entryPoint,
      ObjectProvider<UserDirectoryService> users)
      throws Exception {
    SuperAdminAuthorizationManager<RequestAuthorizationContext> superAdmin =
        new SuperAdminAuthorizationManager<>(users::getObject);
    http.securityMatcher(EndpointRequest.toAnyEndpoint())
        .oauth2ResourceServer(resourceServer ->
            resourceServer
                .jwt(jwt ->
                    jwt.decoder(jwtDecoder)
                        .jwtAuthenticationConverter(new AccessTokenAuthenticationConverter()))
                .authenticationEntryPoint(entryPoint))
        .authorizeHttpRequests(authorize ->
            authorize
                .requestMatchers(EndpointRequest.to(HealthEndpoint.class, InfoEndpoint.class))
                .permitAll()
                .anyRequest()
                .access(superAdmin));
    return defaults.apply(http, headers.forApi()).build();
  }
}
