package com.teamboard.invitation.application;

import com.teamboard.membership.domain.Role;
import java.time.Duration;

/**
 * An invitation email must be sent. Carries the raw token, which exists nowhere else.
 *
 * @param email recipient
 * @param organizationName the inviting organization
 * @param inviterName who invited them
 * @param role the role offered
 * @param token raw single-use token
 * @param validity how long the link works
 */
public record InvitationMailRequestedEvent(
    String email,
    String organizationName,
    String inviterName,
    Role role,
    String token,
    Duration validity) {

  @Override
  public String toString() {
    return "InvitationMailRequestedEvent[email=******, organizationName=******,"
        + " inviterName=******, role="
        + role
        + ", token=******, validity="
        + validity
        + "]";
  }
}
