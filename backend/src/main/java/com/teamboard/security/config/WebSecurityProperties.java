package com.teamboard.security.config;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Transport and browser-facing security settings.
 *
 * @param requireHttps whether the application must only be reached over HTTPS (forced in prod)
 * @param allowedOrigins exact CORS origins ({@code scheme://host[:port]}); wildcards and paths are
 *     rejected at startup because credentials are allowed cross-origin
 */
@Validated
@ConfigurationProperties("teamboard.web")
public record WebSecurityProperties(
    boolean requireHttps, @NotEmpty List<@Pattern(regexp = ORIGIN_PATTERN) String> allowedOrigins) {

  static final String ORIGIN_PATTERN = "^https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?$";

  public WebSecurityProperties {
    allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
  }
}
