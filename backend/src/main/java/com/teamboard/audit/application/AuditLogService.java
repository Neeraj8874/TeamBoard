package com.teamboard.audit.application;

import com.teamboard.audit.domain.AuditEntry;
import com.teamboard.audit.domain.AuditFilter;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reading the audit log. There is no edit API. The caller has the tenant bound already: an org
 * admin through {@code @RequirePermission(AUDIT_READ)}, a super-admin through {@link
 * PlatformAuditLogService}.
 */
@Service
public class AuditLogService {

  private final AuditLogReader reader;

  public AuditLogService(AuditLogReader reader) {
    this.reader = reader;
  }

  /** The org's entries. */
  @Transactional(readOnly = true)
  public Page<AuditEntry> search(UUID orgId, AuditFilter filter, Pageable pageable) {
    return reader.search(Optional.of(orgId), filter, pageable);
  }

  /** Entries in the bound scope: an org's, or the platform's when {@code orgId} is empty. */
  @Transactional(readOnly = true)
  public Page<AuditEntry> searchScope(Optional<UUID> orgId, AuditFilter filter, Pageable pageable) {
    return reader.search(orgId, filter, pageable);
  }
}
