package com.teamboard.audit.application;

import com.teamboard.audit.domain.AuditEntry;
import com.teamboard.audit.domain.AuditFilter;
import com.teamboard.common.tenant.TenantContext;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * The super-admin's view: platform entries (sign-ins, account changes, impersonations), or any one
 * org's entries, including an org that has since been deleted. The org is bound <em>before</em> the
 * read transaction starts, so RLS still confines the query to that one scope.
 */
@Service
public class PlatformAuditLogService {

  private final AuditLogService audit;

  public PlatformAuditLogService(AuditLogService audit) {
    this.audit = audit;
  }

  public Page<AuditEntry> search(Optional<UUID> orgId, AuditFilter filter, Pageable pageable) {
    return TenantContext.callAs(
        orgId.orElse(null), () -> audit.searchScope(orgId, filter, pageable));
  }
}
