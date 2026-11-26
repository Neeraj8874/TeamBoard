package com.teamboard.apikey.application;

/**
 * A new key: the only time its secret value exists outside the client.
 *
 * @param view the stored key
 * @param key the full {@code tb_live_...} value, to show once
 */
public record CreatedApiKey(ApiKeyView view, String key) {

  @Override
  public String toString() {
    return "CreatedApiKey[view=" + view + ", key=******]";
  }
}
