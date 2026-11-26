package com.teamboard.security.config;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.stereotype.Component;

/**
 * The response security headers every filter chain sends. Kept in one place so a new chain cannot
 * forget them and an audit has one class to read.
 */
@Component
public class SecurityHeadersPolicy {

  /** JSON APIs never render HTML, so nothing may load, frame, or submit from their responses. */
  static final String API_CSP =
      "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'";

  /**
   * Swagger UI is a self-hosted static app. It needs same-origin scripts, and inline styles because
   * the bundle sets {@code style} attributes. It still may not be framed.
   */
  static final String API_DOCS_CSP =
      "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; "
          + "frame-ancestors 'none'; base-uri 'none'; form-action 'self'";

  static final long HSTS_MAX_AGE_SECONDS = 31_536_000L;
  static final String PERMISSIONS_POLICY = "camera=(), microphone=(), geolocation=(), payment=()";

  public Customizer<HeadersConfigurer<HttpSecurity>> forApi() {
    return headers -> apply(headers, API_CSP);
  }

  public Customizer<HeadersConfigurer<HttpSecurity>> forApiDocs() {
    return headers -> apply(headers, API_DOCS_CSP);
  }

  private static void apply(HeadersConfigurer<HttpSecurity> headers, String contentSecurityPolicy) {
    headers
        .contentTypeOptions(Customizer.withDefaults())
        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
        .httpStrictTransportSecurity(
            hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(HSTS_MAX_AGE_SECONDS))
        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
        .contentSecurityPolicy(csp -> csp.policyDirectives(contentSecurityPolicy))
        .permissionsPolicyHeader(permissions -> permissions.policy(PERMISSIONS_POLICY));
  }
}
