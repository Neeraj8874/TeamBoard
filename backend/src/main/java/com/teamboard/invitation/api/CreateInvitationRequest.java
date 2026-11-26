package com.teamboard.invitation.api;

import com.teamboard.membership.domain.Role;
import com.teamboard.user.domain.EmailAddress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param email the address to invite
 * @param role the role offered: ADMIN (owners only), MEMBER or VIEWER; never OWNER
 */
public record CreateInvitationRequest(
    @NotBlank @Size(max = EmailAddress.MAX_LENGTH) String email, @NotNull Role role) {

  @Override
  public String toString() {
    return "CreateInvitationRequest[email=******, role=" + role + "]";
  }
}
