package com.teamboard.notification.application;

import java.util.Locale;
import java.util.Map;

/** Human-readable names of OAuth providers for emails. */
final class ProviderNames {

  private static final Map<String, String> KNOWN = Map.of("google", "Google", "github", "GitHub");

  private ProviderNames() {}

  static String displayName(String provider) {
    return KNOWN.getOrDefault(
        provider, provider.substring(0, 1).toUpperCase(Locale.ROOT) + provider.substring(1));
  }
}
