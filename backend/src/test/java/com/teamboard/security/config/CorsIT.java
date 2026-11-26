package com.teamboard.security.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class CorsIT extends AbstractIntegrationTest {

  private static final String ALLOWED = "http://localhost:5173";

  @Autowired private MockMvc mockMvc;

  @Test
  void shouldAllowCredentials_onlyOnTheAuthChainForTheAllowedOrigin() throws Exception {
    mockMvc
        .perform(
            options("/api/auth/refresh")
                .header("Origin", ALLOWED)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "x-xsrf-token"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED))
        .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
  }

  @Test
  void shouldNotAllowCredentials_onTheBearerApi() throws Exception {
    mockMvc
        .perform(
            options("/api/sessions")
                .header("Origin", ALLOWED)
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED))
        .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
  }

  @Test
  void shouldRejectPreflight_fromAnOriginNotOnTheAllowList() throws Exception {
    mockMvc
        .perform(
            options("/api/auth/refresh")
                .header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "POST"))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
  }
}
