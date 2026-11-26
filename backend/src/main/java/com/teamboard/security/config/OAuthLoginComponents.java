package com.teamboard.security.config;

import com.teamboard.security.oauth.IdentityResolvingUserServices;
import com.teamboard.security.oauth.OAuthAuthorizedClients;
import com.teamboard.security.oauth.OAuthLoginFailureHandler;
import com.teamboard.security.oauth.OAuthLoginSuccessHandler;
import com.teamboard.security.oauth.RedisAuthorizationRequestRepository;
import com.teamboard.security.ratelimit.RateLimitFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/**
 * Collaborators of the OAuth login chain, grouped so the chain definition reads as policy.
 *
 * @param requestRepository browser-bound pending authorization requests in Redis
 * @param userServices user-info loading plus identity extraction
 * @param successHandler account resolution and SPA handoff
 * @param failureHandler fixed-vocabulary error redirect
 * @param rateLimitFilter per-IP limit on the redirect and callback
 */
record OAuthLoginComponents(
    RedisAuthorizationRequestRepository requestRepository,
    IdentityResolvingUserServices userServices,
    OAuthLoginSuccessHandler successHandler,
    OAuthLoginFailureHandler failureHandler,
    RateLimitFilter rateLimitFilter) {

  /** Provider tokens are never kept. */
  OAuth2AuthorizedClientRepository authorizedClients() {
    return OAuthAuthorizedClients.discarding();
  }
}
