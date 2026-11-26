package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthIdentity;

/** A provider principal that carries its already extracted {@link OAuthIdentity}. */
public interface OAuthIdentified {

  OAuthIdentity identity();
}
