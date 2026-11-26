package com.teamboard.security.config;

import com.teamboard.auth.application.AuthProperties;
import com.teamboard.notification.application.NotificationProperties;
import com.teamboard.seed.application.DemoDataProperties;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Refuses to start the {@code prod} profile with settings that are acceptable locally but dangerous
 * in production.
 *
 * <p>Bean Validation on the properties records covers shape (non-blank, well-formed, readable key
 * files); this class covers environment-specific policy that spans several records.
 */
@Component
@Profile("prod")
public class ProductionReadinessVerifier implements InitializingBean {

  private static final String HTTPS = "https://";

  private final AuthProperties authProperties;
  private final WebSecurityProperties webSecurityProperties;
  private final NotificationProperties notificationProperties;
  private final DemoDataProperties demoData;

  public ProductionReadinessVerifier(
      AuthProperties authProperties,
      WebSecurityProperties webSecurityProperties,
      NotificationProperties notificationProperties,
      DemoDataProperties demoData) {
    this.authProperties = authProperties;
    this.webSecurityProperties = webSecurityProperties;
    this.notificationProperties = notificationProperties;
    this.demoData = demoData;
  }

  @Override
  public void afterPropertiesSet() {
    List<String> violations = findViolations();
    if (!violations.isEmpty()) {
      throw new IllegalStateException(
          "Refusing to start with insecure production settings: " + String.join("; ", violations));
    }
  }

  /** Returns every violated production rule; empty when the configuration is acceptable. */
  public List<String> findViolations() {
    List<String> violations = new ArrayList<>();
    if (!authProperties.refreshToken().secureCookie()) {
      violations.add("teamboard.auth.refresh-token.secure-cookie must be true");
    }
    if (!webSecurityProperties.requireHttps()) {
      violations.add("teamboard.web.require-https must be true");
    }
    if (!webSecurityProperties.allowedOrigins().stream().allMatch(o -> o.startsWith(HTTPS))) {
      violations.add("teamboard.web.allowed-origins must all use https://");
    }
    if (!notificationProperties.frontendBaseUrl().startsWith(HTTPS)) {
      // Emailed links carry single-use tokens; they must never travel over plain HTTP.
      violations.add("teamboard.notification.frontend-base-url must use https://");
    }
    if (demoData.enabled()) {
      // The seeder only exists in the dev profile, but its public credentials must never be
      // switched on in production, not even by a stray environment variable.
      violations.add("teamboard.seed.enabled must be false");
    }
    return List.copyOf(violations);
  }
}
