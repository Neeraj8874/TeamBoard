package com.teamboard.auth.application.account;

import java.time.Duration;

/**
 * Send the confirmation link to the <em>new</em> address.
 *
 * @param newEmail the address being confirmed
 * @param name greeting name
 * @param token the raw link token
 * @param validity link lifetime
 */
public record EmailChangeRequestedEvent(
    String newEmail, String name, String token, Duration validity) {

  @Override
  public String toString() {
    return "EmailChangeRequestedEvent[token=******]";
  }
}
