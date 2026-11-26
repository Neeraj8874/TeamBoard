package com.teamboard.audit.api;

import com.teamboard.audit.application.PlatformAuditLogService;
import com.teamboard.common.api.PageResponse;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.RequireSuperAdmin;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The super-admin's audit view: platform entries (sign-ins, account changes, impersonations) by
 * default, or one org's entries with {@code ?orgId=} (also for deleted orgs).
 */
@RestController
@NotWhileImpersonating
@RequestMapping("/api/admin/audit-log")
public class PlatformAuditLogController {

  private final PlatformAuditLogService audit;
  private final AuditEntryResponseMapper mapper;

  public PlatformAuditLogController(
      PlatformAuditLogService audit, AuditEntryResponseMapper mapper) {
    this.audit = audit;
    this.mapper = mapper;
  }

  @GetMapping
  @RequireSuperAdmin
  public PageResponse<AuditEntryResponse> search(
      @RequestParam(required = false) UUID orgId,
      @ParameterObject @Valid AuditLogQuery query,
      @ParameterObject Pageable pageable) {
    return PageResponse.of(
        audit.search(Optional.ofNullable(orgId), mapper.toFilter(query), pageable),
        mapper::toResponse);
  }
}
