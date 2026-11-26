package com.teamboard.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientContextTest {

  @Test
  void shouldStripControlCharacters_soUserAgentsCannotForgeLogLines() {
    ClientContext context = new ClientContext("10.0.0.1", "Mozilla\r\nsecurity_event=FAKE");

    assertThat(context.userAgent()).isEqualTo("Mozillasecurity_event=FAKE");
  }

  @Test
  void shouldTruncateLongUserAgents() {
    ClientContext context = new ClientContext("10.0.0.1", "x".repeat(1000));

    assertThat(context.userAgent()).hasSize(ClientContext.MAX_USER_AGENT_LENGTH);
  }

  @Test
  void shouldUseUnknown_whenValuesAreMissing() {
    ClientContext context = new ClientContext(null, " ");

    assertThat(context.ipAddress()).isEqualTo(ClientContext.UNKNOWN);
    assertThat(context.userAgent()).isEqualTo(ClientContext.UNKNOWN);
  }

  @Test
  void shouldReadRemoteAddressAndUserAgentFromTheRequest() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr("203.0.113.9");
    request.addHeader("User-Agent", "curl/8");

    ClientContext context = ClientContextArgumentResolver.from(request);

    assertThat(context).isEqualTo(new ClientContext("203.0.113.9", "curl/8"));
  }
}
