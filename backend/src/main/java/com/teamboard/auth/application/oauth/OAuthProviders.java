package com.teamboard.auth.application.oauth;

import java.util.List;

/** The OAuth providers configured in this deployment (none, if no client credentials are set). */
public interface OAuthProviders {

  /** Registration ids, e.g. {@code google}, {@code github}; sorted. */
  List<String> enabled();
}
