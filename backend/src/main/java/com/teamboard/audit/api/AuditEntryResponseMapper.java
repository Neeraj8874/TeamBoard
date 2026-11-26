package com.teamboard.audit.api;

import com.teamboard.audit.domain.AuditEntry;
import com.teamboard.audit.domain.AuditFilter;
import com.teamboard.common.audit.AuditTarget;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Maps audit entries to responses and query parameters to a filter (hand-written: Optionals). */
@Component
public class AuditEntryResponseMapper {

  public AuditEntryResponse toResponse(AuditEntry entry) {
    return new AuditEntryResponse(
        entry.id(),
        entry.orgId().orElse(null),
        entry.action(),
        entry.actorUserId().orElse(null),
        entry.actorApiKeyId().orElse(null),
        entry.impersonatorId().orElse(null),
        entry.target().map(AuditTarget::type).orElse(null),
        entry.target().map(AuditTarget::id).orElse(null),
        entry.metadata(),
        entry.ipAddress().orElse(null),
        entry.userAgent().orElse(null),
        entry.createdAt());
  }

  public AuditFilter toFilter(AuditLogQuery query) {
    return new AuditFilter(
        Optional.ofNullable(query.action()),
        Optional.ofNullable(query.actorUserId()),
        Optional.ofNullable(query.resourceType()),
        Optional.ofNullable(query.resourceId()),
        Optional.ofNullable(query.from()),
        Optional.ofNullable(query.to()));
  }
}
