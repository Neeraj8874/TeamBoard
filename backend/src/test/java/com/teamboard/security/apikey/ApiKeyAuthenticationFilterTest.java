package com.teamboard.security.apikey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.apikey.application.ApiKeyAuthenticator;
import com.teamboard.apikey.application.VerifiedApiKey;
import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authentication.ApiKeyAuthenticationToken;
import com.teamboard.security.authentication.ApiKeyPrincipal;
import jakarta.servlet.FilterChain;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;

class ApiKeyAuthenticationFilterTest {

  private static final String KEY = "tb_live_abcdefgh2345_" + "a".repeat(52);

  private final ApiKeyAuthenticator authenticator = mock(ApiKeyAuthenticator.class);
  private final AuthenticationEntryPoint entryPoint = mock(AuthenticationEntryPoint.class);
  private final ApiKeyAuthenticationFilter filter =
      new ApiKeyAuthenticationFilter(
          new ProviderManager(new ApiKeyAuthenticationProvider(authenticator)), entryPoint);
  private final FilterChain chain = mock(FilterChain.class);
  private final MockHttpServletRequest request = new MockHttpServletRequest();
  private final MockHttpServletResponse response = new MockHttpServletResponse();

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void shouldPassThrough_withoutAKey() throws Exception {
    filter.doFilter(request, response, chain);

    verify(chain).doFilter(request, response);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void shouldAuthenticateAValidKey_dropingTheSecret() throws Exception {
    UUID keyId = UUID.randomUUID();
    when(authenticator.authenticate(KEY))
        .thenReturn(
            Optional.of(
                new VerifiedApiKey(
                    keyId, UUID.randomUUID(), UUID.randomUUID(), Set.of(Permission.TASK_READ))));
    request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);

    filter.doFilter(request, response, chain);

    verify(chain).doFilter(request, response);
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    assertThat(authentication).isInstanceOf(ApiKeyAuthenticationToken.class);
    assertThat(authentication.isAuthenticated()).isTrue();
    assertThat(authentication.getName()).isEqualTo("api-key:" + keyId);
    assertThat(((ApiKeyPrincipal) authentication.getPrincipal()).scopes())
        .containsExactly(Permission.TASK_READ);
    assertThat(((ApiKeyAuthenticationToken) authentication).presentedKey()).isEmpty();
    assertThat(authentication.getCredentials()).isEqualTo("");
  }

  @Test
  void shouldAnswer401_forAnInvalidKey() throws Exception {
    when(authenticator.authenticate(KEY)).thenReturn(Optional.empty());
    request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);

    filter.doFilter(request, response, chain);

    verify(entryPoint).commence(any(), any(), any());
    verify(chain, never()).doFilter(any(), any());
  }

  @Test
  void shouldAnswer401_forAKeyAlongsideAnAuthorizationHeader() throws Exception {
    request.addHeader(ApiKeyAuthenticationFilter.HEADER, KEY);
    request.addHeader("Authorization", "Bearer x");

    filter.doFilter(request, response, chain);

    verify(entryPoint).commence(any(), any(), any());
    verify(authenticator, never()).authenticate(any());
  }

  @Test
  void shouldOnlySupportApiKeyTokens() {
    ApiKeyAuthenticationProvider provider = new ApiKeyAuthenticationProvider(authenticator);

    assertThat(provider.supports(ApiKeyAuthenticationToken.class)).isTrue();
    assertThat(provider.supports(Authentication.class)).isFalse();
    assertThat(ApiKeyAuthenticationToken.unverified(KEY).getName()).doesNotContain(KEY);
  }
}
