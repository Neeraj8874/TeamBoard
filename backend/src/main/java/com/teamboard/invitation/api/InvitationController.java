package com.teamboard.invitation.api;

import com.teamboard.common.api.PageResponse;
import com.teamboard.invitation.application.InvitationManagementService;
import com.teamboard.invitation.application.InvitationService;
import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.security.authorization.RequirePermission;
import com.teamboard.user.domain.EmailAddress;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** An organization's invitations: sending, listing and revoking ({@code member:invite}). */
@RestController
@RequestMapping("/api/orgs/{orgId}/invitations")
public class InvitationController {

  private final InvitationService invitations;
  private final InvitationManagementService management;
  private final InvitationResponseMapper mapper;
  private final CurrentActor currentActor;

  public InvitationController(
      InvitationService invitations,
      InvitationManagementService management,
      InvitationResponseMapper mapper,
      CurrentActor currentActor) {
    this.invitations = invitations;
    this.management = management;
    this.mapper = mapper;
    this.currentActor = currentActor;
  }

  /** Emails an invitation link; any earlier pending invitation of that address stops working. */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RequirePermission(Permission.MEMBER_INVITE)
  public InvitationResponse invite(
      @PathVariable UUID orgId, @Valid @RequestBody CreateInvitationRequest request) {
    return mapper.toResponse(
        invitations.invite(
            currentActor.require(), new EmailAddress(request.email()), request.role()));
  }

  @GetMapping
  @RequirePermission(Permission.MEMBER_INVITE)
  public PageResponse<InvitationResponse> list(
      @PathVariable UUID orgId, @ParameterObject Pageable pageable) {
    return PageResponse.of(management.list(orgId, pageable), mapper::toResponse);
  }

  @DeleteMapping("/{invitationId}")
  @RequirePermission(Permission.MEMBER_INVITE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void revoke(@PathVariable UUID orgId, @PathVariable UUID invitationId) {
    management.revoke(currentActor.require(), invitationId);
  }
}
