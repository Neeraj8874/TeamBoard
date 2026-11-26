package com.teamboard.security.ratelimit;

import static com.teamboard.support.BeanValidation.violationsOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamboard.support.PropertyFixtures;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

class RateLimitingTest {

  private final RateLimiter limiter = mock(RateLimiter.class);
  private final RateLimitInterceptor interceptor = new RateLimitInterceptor(limiter);

  @Test
  void shouldConsumePerIpBucket_andWriteRateLimitHeaders() throws Exception {
    when(limiter.consume(RateLimitPolicy.LOGIN_PER_IP, "203.0.113.5"))
        .thenReturn(new RateLimitDecision(true, 20, 19, Duration.ofMillis(2500), Duration.ZERO));
    MockHttpServletResponse response = new MockHttpServletResponse();

    boolean proceed = interceptor.preHandle(request(), response, handler("limited"));

    assertThat(proceed).isTrue();
    assertThat(response.getHeader("RateLimit-Limit")).isEqualTo("20");
    assertThat(response.getHeader("RateLimit-Remaining")).isEqualTo("19");
    assertThat(response.getHeader("RateLimit-Reset")).isEqualTo("3");
  }

  @Test
  void shouldReject_withRetryAfterWhenBucketIsEmpty() throws Exception {
    when(limiter.consume(any(), any()))
        .thenReturn(
            new RateLimitDecision(false, 20, 0, Duration.ofSeconds(60), Duration.ofSeconds(3)));
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(() -> interceptor.preHandle(request(), response, handler("limited")))
        .isInstanceOfSatisfying(
            RateLimitExceededException.class,
            e -> assertThat(e.retryAfter()).isEqualTo(Duration.ofSeconds(3)));
    assertThat(response.getHeader("RateLimit-Remaining")).isEqualTo("0");
  }

  @Test
  void shouldIgnoreHandlersWithoutTheAnnotation() throws Exception {
    assertThat(interceptor.preHandle(request(), new MockHttpServletResponse(), handler("open")))
        .isTrue();
    assertThat(interceptor.preHandle(request(), new MockHttpServletResponse(), new Object()))
        .isTrue();

    verifyNoInteractions(limiter);
  }

  @Test
  void shouldHashKeys_soRedisNeverStoresIpsOrEmails() {
    String key =
        new String(
            Bucket4jRedisRateLimiter.redisKey(
                RateLimitPolicy.LOGIN_PER_ACCOUNT, "Alice@Example.com"),
            StandardCharsets.UTF_8);

    assertThat(key).startsWith("tb:rl:login_per_account:").doesNotContain("alice");
    assertThat(key)
        .isEqualTo(
            new String(
                Bucket4jRedisRateLimiter.redisKey(
                    RateLimitPolicy.LOGIN_PER_ACCOUNT, "alice@example.com"),
                StandardCharsets.UTF_8));
  }

  @Test
  void shouldRequireALimitForEveryPolicy() {
    RateLimitProperties complete = PropertyFixtures.rateLimits(5, Duration.ofMinutes(1));
    RateLimitProperties incomplete =
        PropertyFixtures.without(complete, RateLimitPolicy.REFRESH_PER_IP);

    assertThat(violationsOf(complete)).isEmpty();
    assertThat(violationsOf(incomplete)).anyMatch(v -> v.startsWith("everyPolicyConfigured"));
  }

  @Test
  void shouldEnforce_byThrowingWhenDecisionRejects() {
    RateLimiter rejecting =
        (policy, key) -> new RateLimitDecision(false, 1, 0, Duration.ZERO, Duration.ofSeconds(9));

    assertThatThrownBy(() -> rejecting.enforce(RateLimitPolicy.SIGNUP_PER_ACCOUNT, "k"))
        .isInstanceOf(RateLimitExceededException.class);
  }

  @Test
  void shouldRoundResetUp_toWholeSeconds() {
    assertThat(RateLimitHeaders.ceilSeconds(Duration.ofSeconds(2))).isEqualTo(2);
    assertThat(RateLimitHeaders.ceilSeconds(Duration.ofMillis(2001))).isEqualTo(3);
  }

  private static MockHttpServletRequest request() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
    request.setRemoteAddr("203.0.113.5");
    return request;
  }

  private static HandlerMethod handler(String name) throws NoSuchMethodException {
    Method method = Endpoints.class.getDeclaredMethod(name);
    return new HandlerMethod(new Endpoints(), method);
  }

  static class Endpoints {

    @RateLimited(RateLimitPolicy.LOGIN_PER_IP)
    void limited() {
      // Target for the interceptor; never invoked.
    }

    void open() {
      // Target for the interceptor; never invoked.
    }
  }
}
