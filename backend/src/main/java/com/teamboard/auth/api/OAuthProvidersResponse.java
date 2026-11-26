package com.teamboard.auth.api;

import java.util.List;

/**
 * @param providers configured providers; the SPA shows a button for each and none if empty
 */
public record OAuthProvidersResponse(List<String> providers) {

  public OAuthProvidersResponse {
    providers = List.copyOf(providers);
  }
}
