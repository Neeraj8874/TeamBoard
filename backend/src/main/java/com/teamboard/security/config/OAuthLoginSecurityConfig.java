package com.teamboard.security.config;

import com.teamboard.security.oauth.IdentityResolvingUserServices;
import com.teamboard.security.oauth.OAuthClientRegistrations;
import com.teamboard.security.oauth.OAuthLoginFailureHandler;
import com.teamboard.security.oauth.OAuthLoginSuccessHandler;
import com.teamboard.security.oauth.RedisAuthorizationRequestRepository;
import com.teamboard.security.ratelimit.RateLimitFilters;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Chain 3, {@code /oauth2/**} and {@code /login/oauth2/**}: the browser half of OAuth sign-in.
 *
 * <ul>
 *   <li>{@code GET /oauth2/authorization/{provider}} redirects to the provider with {@code state},
 *       PKCE ({@code S256}) and, for OpenID Connect, a {@code nonce}.
 *   <li>{@code GET /login/oauth2/code/{provider}} is the callback: Spring Security checks the state
 *       against the browser-bound request, redeems the code with the PKCE verifier, verifies the ID
 *       token, then our success handler hands off to the SPA.
 * </ul>
 *
 * <p>Stateless like every other chain (the pending request lives in Redis, ADR-0018). Every other
 * path here, and everything when no provider is configured, is denied.
 */
@Configuration(proxyBeanMethods = false)
public class OAuthLoginSecurityConfig {

  static final String AUTHORIZATION_BASE = "/oauth2/authorization";

  @Bean
  @Order(SecurityChainOrder.OAUTH2_LOGIN)
  public SecurityFilterChain oauthLoginSecurityFilterChain(
      HttpSecurity http,
      AuthChainDependencies dependencies,
      OAuthClientRegistrations registrations,
      OAuthLoginComponents components)
      throws Exception {
    http.securityMatcher("/oauth2/**", "/login/oauth2/**");
    if (registrations.isEmpty()) {
      http.authorizeHttpRequests(authorize -> authorize.anyRequest().denyAll());
    } else {
      configureLogin(http, registrations, components);
    }
    return dependencies.defaults().apply(http, dependencies.headers().forApi()).build();
  }

  private static void configureLogin(
      HttpSecurity http, OAuthClientRegistrations registrations, OAuthLoginComponents components)
      throws Exception {
    DefaultOAuth2AuthorizationRequestResolver resolver =
        new DefaultOAuth2AuthorizationRequestResolver(registrations, AUTHORIZATION_BASE);
    resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
    http.oauth2Login(login ->
            login
                .clientRegistrationRepository(registrations)
                .authorizedClientRepository(components.authorizedClients())
                .authorizationEndpoint(endpoint ->
                    endpoint
                        .authorizationRequestResolver(resolver)
                        .authorizationRequestRepository(components.requestRepository()))
                .userInfoEndpoint(userInfo ->
                    userInfo
                        .userService(components.userServices().oauth2UserService())
                        .oidcUserService(components.userServices().oidcUserService()))
                .successHandler(components.successHandler())
                .failureHandler(components.failureHandler()))
        .addFilterBefore(
            components.rateLimitFilter(), OAuth2AuthorizationRequestRedirectFilter.class)
        .authorizeHttpRequests(authorize ->
            authorize
                .requestMatchers(HttpMethod.GET, AUTHORIZATION_BASE + "/*", "/login/oauth2/code/*")
                .permitAll()
                .anyRequest()
                .denyAll());
  }

  @Bean
  OAuthLoginComponents oauthLoginComponents(
      RedisAuthorizationRequestRepository requestRepository,
      IdentityResolvingUserServices userServices,
      OAuthLoginSuccessHandler successHandler,
      OAuthLoginFailureHandler failureHandler,
      RateLimitFilters rateLimitFilters) {
    return new OAuthLoginComponents(
        requestRepository,
        userServices,
        successHandler,
        failureHandler,
        rateLimitFilters.perIp(RateLimitPolicy.OAUTH_FLOW_PER_IP));
  }
}
