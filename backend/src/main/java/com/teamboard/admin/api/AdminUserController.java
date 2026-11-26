package com.teamboard.admin.api;

import com.teamboard.admin.application.ImpersonationService;
import com.teamboard.common.api.PageResponse;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.RequireSuperAdmin;
import com.teamboard.security.authorization.RequiresRecentAuth;
import com.teamboard.user.application.UserDirectoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Super-admin user list and impersonation. */
@RestController
@NotWhileImpersonating
@RequestMapping("/api/admin/users")
public class AdminUserController {

  private final UserDirectoryService users;
  private final ImpersonationService impersonations;
  private final AdminResponseMapper mapper;

  public AdminUserController(
      UserDirectoryService users, ImpersonationService impersonations, AdminResponseMapper mapper) {
    this.users = users;
    this.impersonations = impersonations;
    this.mapper = mapper;
  }

  /** Accounts, by email; {@code email} filters to addresses containing it. */
  @GetMapping
  @RequireSuperAdmin
  public PageResponse<AdminUserResponse> list(
      @RequestParam(defaultValue = "") @Size(max = 254) String email,
      @ParameterObject Pageable pageable) {
    return PageResponse.of(users.search(email, pageable), mapper::toResponse);
  }

  @GetMapping("/{userId}")
  @RequireSuperAdmin
  public AdminUserResponse get(@PathVariable UUID userId) {
    return mapper.toResponse(users.get(userId));
  }

  /**
   * Starts impersonating {@code userId} for at most 30 minutes. Needs a reason and sudo mode; never
   * for oneself or another super-admin.
   */
  @PostMapping("/{userId}/impersonation")
  @ResponseStatus(HttpStatus.CREATED)
  @RequireSuperAdmin
  @RequiresRecentAuth
  public ImpersonationResponse impersonate(
      @AuthenticationPrincipal AuthenticatedUser admin,
      @PathVariable UUID userId,
      @Valid @RequestBody StartImpersonationRequest request) {
    return mapper.toResponse(
        impersonations.start(admin.userId(), admin.sessionId(), userId, request.reason()));
  }
}
