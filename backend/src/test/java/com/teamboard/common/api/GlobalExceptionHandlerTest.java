package com.teamboard.common.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;
import com.teamboard.common.domain.RetryLaterException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

  private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    ProblemDetailFactory factory = new ProblemDetailFactory(Clock.fixed(NOW, ZoneOffset.UTC));
    mockMvc =
        MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new GlobalExceptionHandler(factory))
            .build();
  }

  @Test
  void shouldMapDomainExceptionToProblemWithCodeAndCategoryStatus() throws Exception {
    mockMvc
        .perform(get("/domain"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:widget-not-found"))
        .andExpect(jsonPath("$.detail").value("Widget not found."))
        .andExpect(jsonPath("$.timestamp").value(NOW.toString()));
  }

  @Test
  void shouldReturnGeneric500WithoutLeakingExceptionDetails_whenUnexpectedExceptionThrown()
      throws Exception {
    mockMvc
        .perform(get("/unexpected"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:internal-error"))
        .andExpect(jsonPath("$.detail").value(GlobalExceptionHandler.UNEXPECTED_ERROR_DETAIL))
        .andExpect(content().string(not(containsString("db-password-in-message"))))
        .andExpect(content().string(not(containsString("IllegalStateException"))));
  }

  @Test
  void shouldListFieldViolationsWithoutRejectedValues_whenValidationFails() throws Exception {
    mockMvc
        .perform(
            post("/validated")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email-secret123\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:validation-failed"))
        .andExpect(jsonPath("$.errors[0].field").value("email"))
        .andExpect(content().string(not(containsString("secret123"))));
  }

  @Test
  void shouldEnrichFrameworkProblems_whenBodyIsUnreadable() throws Exception {
    mockMvc
        .perform(post("/validated").contentType(MediaType.APPLICATION_JSON).content("{broken"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:bad-request"))
        .andExpect(jsonPath("$.timestamp").value(NOW.toString()));
  }

  @Test
  void shouldRethrowAccessDenied_soSecurityFilterChainDecidesStatus() {
    GlobalExceptionHandler handler =
        new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()));
    AccessDeniedException denied = new AccessDeniedException("denied");

    assertThatThrownBy(() -> handler.rethrowAccessDenied(denied)).isSameAs(denied);
  }

  @Test
  void shouldRethrowAuthenticationFailure_soEntryPointAnswers401() {
    GlobalExceptionHandler handler =
        new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()));
    BadCredentialsException failure = new BadCredentialsException("bad");

    assertThatThrownBy(() -> handler.rethrowAuthenticationFailure(failure)).isSameAs(failure);
  }

  @ParameterizedTest
  @EnumSource(ErrorCategory.class)
  void shouldMapEveryErrorCategoryToAClientErrorStatus(ErrorCategory category) {
    HttpStatus status = GlobalExceptionHandler.statusFor(category);

    assertThat(status.is4xxClientError()).isTrue();
  }

  @Test
  void shouldAnswer429WithRetryAfterInWholeSeconds_whenRateLimited() throws Exception {
    mockMvc
        .perform(get("/limited"))
        .andExpect(status().isTooManyRequests())
        .andExpect(header().string("Retry-After", "3"))
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:slow-down"));
  }

  @RestController
  static class ThrowingController {

    @GetMapping("/limited")
    String limited() {
      throw new SlowDownException();
    }

    @GetMapping("/domain")
    String domain() {
      throw new WidgetNotFoundException();
    }

    @GetMapping("/unexpected")
    String unexpected() {
      throw new IllegalStateException("db-password-in-message");
    }

    @PostMapping("/validated")
    String validated(@Valid @RequestBody SampleRequest request) {
      return request.email();
    }
  }

  record SampleRequest(@NotBlank @Email String email) {}

  static final class SlowDownException extends RetryLaterException {
    private static final long serialVersionUID = 1L;

    SlowDownException() {
      super("slow-down", "Slow down.", Duration.ofMillis(2001));
    }
  }

  static final class WidgetNotFoundException extends DomainException {
    private static final long serialVersionUID = 1L;

    WidgetNotFoundException() {
      super("widget-not-found", ErrorCategory.NOT_FOUND, "Widget not found.");
    }
  }
}
