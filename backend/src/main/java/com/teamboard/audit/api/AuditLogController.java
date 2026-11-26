package com.teamboard.audit.api;

import com.teamboard.audit.application.AuditLogService;
import com.teamboard.common.api.PageResponse;
import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authorization.RequirePermission;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** An org's audit log, newest first ({@code audit:read}). Read-only: there is no edit API. */
@RestController
@RequestMapping("/api/orgs/{orgId}/audit-log")
public class AuditLogController {

  private final AuditLogService audit;
  private final AuditEntryResponseMapper mapper;

  public AuditLogController(AuditLogService audit, AuditEntryResponseMapper mapper) {
    this.audit = audit;
    this.mapper = mapper;
  }

  @GetMapping
  @RequirePermission(Permission.AUDIT_READ)
  public PageResponse<AuditEntryResponse> search(
      @PathVariable UUID orgId,
      @ParameterObject @Valid AuditLogQuery query,
      @ParameterObject Pageable pageable) {
    return PageResponse.of(
        audit.search(orgId, mapper.toFilter(query), pageable), mapper::toResponse);
  }
}
