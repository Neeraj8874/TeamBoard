package com.teamboard.apikey.domain;

/** Lifecycle state of an API key at a given instant. */
public enum ApiKeyStatus {
  ACTIVE,
  EXPIRED,
  REVOKED
}
