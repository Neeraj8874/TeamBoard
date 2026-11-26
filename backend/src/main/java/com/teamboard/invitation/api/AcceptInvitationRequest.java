package com.teamboard.invitation.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param token the raw token from the invitation link's fragment
 */
public record AcceptInvitationRequest(@NotBlank @Size(max = 128) String token) {

  @Override
  public String toString() {
    return "AcceptInvitationRequest[token=******]";
  }
}
