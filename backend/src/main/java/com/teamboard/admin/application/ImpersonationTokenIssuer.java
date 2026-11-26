package com.teamboard.admin.application;

import com.teamboard.auth.application.AccessToken;

/**
 * Signs impersonation tokens: access tokens for {@code userId} that also carry the RFC 8693 {@code
 * act} claim naming the super-admin and their session. Port; implemented with Nimbus.
 */
public interface ImpersonationTokenIssuer {

  AccessToken issue(Impersonation impersonation);
}
