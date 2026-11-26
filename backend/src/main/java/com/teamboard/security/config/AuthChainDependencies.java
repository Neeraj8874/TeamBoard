package com.teamboard.security.config;

import com.teamboard.auth.application.AuthProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Collaborators of the auth filter chain, grouped so the chain definition reads as policy.
 *
 * @param defaults shared chain settings
 * @param headers security headers
 * @param cors CORS allow-list
 * @param webSecurity allowed origins
 * @param authProperties cookie settings
 * @param accessDeniedHandler ProblemDetail 403 writer, also used by the origin check
 */
@Component
public record AuthChainDependencies(
    StatelessChainDefaults defaults,
    SecurityHeadersPolicy headers,
    UrlBasedCorsConfigurationSource cors,
    WebSecurityProperties webSecurity,
    AuthProperties authProperties,
    ProblemDetailAccessDeniedHandler accessDeniedHandler) {}
