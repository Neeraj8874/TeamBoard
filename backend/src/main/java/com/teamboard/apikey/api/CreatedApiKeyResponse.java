package com.teamboard.apikey.api;

/**
 * A newly created key. {@code key} is shown this one time only and cannot be retrieved again.
 *
 * @param apiKey the stored key
 * @param key the full secret value, {@code tb_live_<prefix>_<secret>}
 */
public record CreatedApiKeyResponse(ApiKeyResponse apiKey, String key) {

  @Override
  public String toString() {
    return "CreatedApiKeyResponse[apiKey=" + apiKey + ", key=******]";
  }
}
