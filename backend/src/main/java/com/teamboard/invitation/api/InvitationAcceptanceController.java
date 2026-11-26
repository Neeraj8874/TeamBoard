package com.teamboard.invitation.api;

import com.teamboard.invitation.application.InvitationAcceptanceService;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.RequireUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Accepting an invitation. User-scoped, not org-scoped: the invitee is not a member yet, and the
 * org comes from the token, never from the request.
 */
@RestController
@RequestMapping("/api/invitations")
public class InvitationAcceptanceController {

  private final InvitationAcceptanceService acceptance;
  private final InvitationResponseMapper mapper;

  public InvitationAcceptanceController(
      InvitationAcceptanceService acceptance, InvitationResponseMapper mapper) {
    this.acceptance = acceptance;
    this.mapper = mapper;
  }

  /** Joins the org with the invited role. The caller's verified email must be the invited one. */
  @PostMapping("/accept")
  @RequireUser
  @NotWhileImpersonating
  public AcceptedInvitationResponse accept(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody AcceptInvitationRequest request) {
    return mapper.toResponse(acceptance.accept(user.userId(), request.token()));
  }
}
