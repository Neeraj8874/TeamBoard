package com.teamboard.notification.application;

/**
 * A plain-text email ready to send.
 *
 * @param to recipient address
 * @param subject subject line
 * @param body plain-text body; may contain single-use links, so it is never logged
 */
public record OutgoingMail(String to, String subject, String body) {

  @Override
  public String toString() {
    return "OutgoingMail[to=******, subject=" + subject + ", body=******]";
  }
}
