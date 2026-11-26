package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthProperties;
import com.teamboard.notification.application.NotificationProperties;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

/**
 * Where the browser goes after the provider callback: the SPA's callback route, with either the
 * one-time code or an error code from a fixed vocabulary. Never a token, and never text taken from
 * the provider's response (that would be a reflection vector).
 */
@Component
public class OAuthRedirects {

  private final NotificationProperties notification;
  private final OAuthProperties oauth;

  public OAuthRedirects(NotificationProperties notification, OAuthProperties oauth) {
    this.notification = notification;
    this.oauth = oauth;
  }

  /** SPA URL carrying the one-time handoff code. */
  public String withCode(String code) {
    return callback() + "?code=" + encode(code);
  }

  /** SPA URL carrying an error code; {@code errorCode} must be one of ours, never external text. */
  public String withError(String errorCode) {
    return callback() + "?error=" + encode(errorCode);
  }

  private String callback() {
    return notification.frontendBaseUrl() + oauth.frontendCallbackPath();
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }
}
