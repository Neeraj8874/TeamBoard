package com.teamboard.org.api;

import com.teamboard.common.api.PageResponse;
import com.teamboard.membership.domain.Permission;
import com.teamboard.org.application.OrganizationDeletionService;
import com.teamboard.org.application.OrganizationService;
import com.teamboard.org.application.OwnershipTransferService;
import com.teamboard.org.application.PermissionsView;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.security.authorization.RequirePermission;
import com.teamboard.security.authorization.RequireUser;
import com.teamboard.security.authorization.RequiresRecentAuth;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Organizations (tenants). Ownership transfer and deletion need a recent re-authentication ({@link
 * RequiresRecentAuth}).
 */
@RestController
@RequestMapping("/api/orgs")
public class OrganizationController {

  private final OrganizationService organizations;
  private final OrganizationResponseMapper mapper;
  private final CurrentActor currentActor;
  private final OwnershipTransferService ownershipTransfer;
  private final OrganizationDeletionService deletion;

  public OrganizationController(
      OrganizationService organizations,
      OrganizationResponseMapper mapper,
      CurrentActor currentActor,
      OwnershipTransferService ownershipTransfer,
      OrganizationDeletionService deletion) {
    this.organizations = organizations;
    this.mapper = mapper;
    this.currentActor = currentActor;
    this.ownershipTransfer = ownershipTransfer;
    this.deletion = deletion;
  }

  /** Any verified user may create an organization and becomes its OWNER. */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RequireUser
  public OrganizationResponse create(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody CreateOrganizationRequest request) {
    return mapper.toResponse(organizations.create(user.userId(), request.name()));
  }

  /** The caller's organizations: scoped to the caller, no org parameter to tamper with. */
  @GetMapping
  @RequireUser
  public PageResponse<MyOrganizationResponse> listMine(
      @AuthenticationPrincipal AuthenticatedUser user, @ParameterObject Pageable pageable) {
    return PageResponse.of(organizations.listMine(user.userId(), pageable), mapper::toResponse);
  }

  @GetMapping("/{orgId}")
  @RequirePermission(Permission.ORG_READ)
  public OrganizationResponse get(@PathVariable UUID orgId) {
    return mapper.toResponse(organizations.get(orgId));
  }

  @PatchMapping("/{orgId}")
  @RequirePermission(Permission.ORG_UPDATE)
  public OrganizationResponse rename(
      @PathVariable UUID orgId, @Valid @RequestBody UpdateOrganizationRequest request) {
    return mapper.toResponse(organizations.rename(orgId, request.name()));
  }

  /**
   * Deletes the org and everything in it. Owner only, and only within minutes of re-authenticating.
   */
  @DeleteMapping("/{orgId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequirePermission(Permission.ORG_DELETE)
  @RequiresRecentAuth
  public void delete(@PathVariable UUID orgId) {
    deletion.delete(currentActor.require());
  }

  /** The caller's role and effective permissions here; drives the SPA's {@code <Can>}. */
  @GetMapping("/{orgId}/me/permissions")
  @RequirePermission(Permission.ORG_READ)
  public PermissionsResponse myPermissions(@PathVariable UUID orgId) {
    return mapper.toResponse(PermissionsView.of(currentActor.require()));
  }

  /**
   * Hands the org to another member, who becomes OWNER; the caller becomes ADMIN. Only the owner,
   * and only within minutes of confirming their password.
   */
  @PostMapping("/{orgId}/ownership-transfer")
  @RequirePermission(Permission.ORG_TRANSFER_OWNERSHIP)
  @RequiresRecentAuth
  public OrganizationResponse transferOwnership(
      @PathVariable UUID orgId, @Valid @RequestBody TransferOwnershipRequest request) {
    return mapper.toResponse(
        ownershipTransfer.transfer(currentActor.require(), request.newOwnerId()));
  }
}
