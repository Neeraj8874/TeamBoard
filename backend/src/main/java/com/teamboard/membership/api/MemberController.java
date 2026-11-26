package com.teamboard.membership.api;

import com.teamboard.common.api.PageResponse;
import com.teamboard.membership.application.MemberAdministrationService;
import com.teamboard.membership.application.MemberQueryService;
import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.security.authorization.RequirePermission;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * An organization's members: listing, role changes and removal. Who may change whom is decided by
 * {@code RoleAssignmentPolicy} after the permission check.
 */
@RestController
@RequestMapping("/api/orgs/{orgId}/members")
public class MemberController {

  private final MemberQueryService members;
  private final MemberAdministrationService administration;
  private final MemberResponseMapper mapper;
  private final CurrentActor currentActor;

  public MemberController(
      MemberQueryService members,
      MemberAdministrationService administration,
      MemberResponseMapper mapper,
      CurrentActor currentActor) {
    this.members = members;
    this.administration = administration;
    this.mapper = mapper;
    this.currentActor = currentActor;
  }

  @GetMapping
  @RequirePermission(Permission.MEMBER_READ)
  public PageResponse<MemberResponse> listMembers(
      @PathVariable UUID orgId, @ParameterObject Pageable pageable) {
    return PageResponse.of(members.listMembers(orgId, pageable), mapper::toResponse);
  }

  @PatchMapping("/{userId}")
  @RequirePermission(Permission.MEMBER_UPDATE_ROLE)
  public MemberResponse changeRole(
      @PathVariable UUID orgId,
      @PathVariable UUID userId,
      @Valid @RequestBody UpdateMemberRoleRequest request) {
    return mapper.toResponse(
        administration.changeRole(currentActor.require(), userId, request.role()));
  }

  @DeleteMapping("/{userId}")
  @RequirePermission(Permission.MEMBER_REMOVE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(@PathVariable UUID orgId, @PathVariable UUID userId) {
    administration.remove(currentActor.require(), userId);
  }
}
