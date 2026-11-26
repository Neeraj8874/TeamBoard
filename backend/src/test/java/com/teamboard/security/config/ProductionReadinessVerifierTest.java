package com.teamboard.security.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.notification.application.NotificationProperties;
import com.teamboard.seed.application.DemoDataProperties;
import com.teamboard.support.PropertyFixtures;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductionReadinessVerifierTest {

  private static final String HTTPS_APP = "https://app.example.com";

  @Test
  void shouldStart_whenAllProductionRulesHold() {
    ProductionReadinessVerifier verifier = verifier(true, true, List.of(HTTPS_APP), HTTPS_APP);

    assertThatCode(verifier::afterPropertiesSet).doesNotThrowAnyException();
  }

  @Test
  void shouldRefuseToStart_whenRefreshCookieIsNotSecure() {
    ProductionReadinessVerifier verifier = verifier(false, true, List.of(HTTPS_APP), HTTPS_APP);

    assertThatThrownBy(verifier::afterPropertiesSet)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("secure-cookie");
  }

  @Test
  void shouldRefuseToStart_whenEmailLinksWouldUsePlainHttp() {
    ProductionReadinessVerifier verifier =
        verifier(true, true, List.of(HTTPS_APP), "http://app.example.com");

    assertThat(verifier.findViolations()).singleElement().asString().contains("frontend-base-url");
  }

  @Test
  void shouldRefuseToStart_whenDemoDataIsEnabled() {
    ProductionReadinessVerifier verifier =
        new ProductionReadinessVerifier(
            PropertyFixtures.auth(PropertyFixtures.refreshToken(true)),
            new WebSecurityProperties(true, List.of(HTTPS_APP)),
            new NotificationProperties("no-reply@example.com", HTTPS_APP),
            demoData(true));

    assertThat(verifier.findViolations()).singleElement().asString().contains("teamboard.seed");
  }

  @Test
  void shouldReportEveryViolation_whenSeveralRulesAreBroken() {
    ProductionReadinessVerifier verifier =
        verifier(
            false,
            false,
            List.of("https://ok.example.com", "http://app.example.com"),
            "http://app.example.com");

    assertThat(verifier.findViolations())
        .hasSize(4)
        .anyMatch(v -> v.contains("secure-cookie"))
        .anyMatch(v -> v.contains("require-https"))
        .anyMatch(v -> v.contains("allowed-origins"))
        .anyMatch(v -> v.contains("frontend-base-url"));
  }

  private static ProductionReadinessVerifier verifier(
      boolean secureCookie, boolean requireHttps, List<String> origins, String frontend) {
    return new ProductionReadinessVerifier(
        PropertyFixtures.auth(PropertyFixtures.refreshToken(secureCookie)),
        new WebSecurityProperties(requireHttps, origins),
        new NotificationProperties("no-reply@example.com", frontend),
        demoData(false));
  }

  private static DemoDataProperties demoData(boolean enabled) {
    return new DemoDataProperties(
        enabled, "TeamBoard-demo-2026", "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP");
  }
}
