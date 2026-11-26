package com.teamboard.security.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

class OriginVerificationFilterTest {

  private static final String ALLOWED = "https://app.example.com";

  private final AccessDeniedHandler denied = mock(AccessDeniedHandler.class);
  private final FilterChain chain = mock(FilterChain.class);
  private final OriginVerificationFilter filter =
      new OriginVerificationFilter(
          List.of(ALLOWED),
          PathPatternRequestMatcher.withDefaults().matcher("/api/auth/refresh"),
          denied);

  @Test
  void shouldPass_whenOriginIsAllowed() throws Exception {
    run(post("/api/auth/refresh", ALLOWED));

    verify(chain).doFilter(any(), any());
  }

  @Test
  void shouldReject_whenCookieEndpointHasNoOrigin() throws Exception {
    run(post("/api/auth/refresh", null));

    verify(denied).handle(any(), any(), any(UntrustedOriginException.class));
    verify(chain, never()).doFilter(any(), any());
  }

  @Test
  void shouldReject_whenOriginIsForeignEvenOnCredentialEndpoints() throws Exception {
    run(post("/api/auth/login", "https://evil.example"));

    verify(denied).handle(any(), any(), any(UntrustedOriginException.class));
  }

  @Test
  void shouldAllowMissingOrigin_onNonCookieEndpoints() throws Exception {
    run(post("/api/auth/login", null));

    verify(chain).doFilter(any(), any());
  }

  @Test
  void shouldIgnoreSafeMethods() throws Exception {
    MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/auth/csrf");
    get.addHeader("Origin", "https://evil.example");

    run(get);

    verify(chain).doFilter(any(), any());
  }

  @Test
  void shouldTreatTheLiteralNullOriginAsUntrusted() throws Exception {
    run(post("/api/auth/refresh", "null"));

    verify(denied).handle(any(), any(), any());
    assertThat(new UntrustedOriginException().getMessage()).contains("Origin");
  }

  private void run(MockHttpServletRequest request) throws Exception {
    filter.doFilter(request, new MockHttpServletResponse(), chain);
  }

  private static MockHttpServletRequest post(String path, String origin) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
    if (origin != null) {
      request.addHeader("Origin", origin);
    }
    return request;
  }
}
