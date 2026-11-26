package com.teamboard.security.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Deny-by-default backstop. Any request no specific chain claims is rejected (401 when anonymous,
 * 403 otherwise), so a forgotten route can never be silently open.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class CatchAllSecurityConfig {

  @Bean
  @Order(SecurityChainOrder.CATCH_ALL)
  public SecurityFilterChain catchAllSecurityFilterChain(
      HttpSecurity http, StatelessChainDefaults defaults, SecurityHeadersPolicy headers)
      throws Exception {
    http.authorizeHttpRequests(authorize -> authorize.anyRequest().denyAll());
    return defaults.apply(http, headers.forApi()).build();
  }
}
