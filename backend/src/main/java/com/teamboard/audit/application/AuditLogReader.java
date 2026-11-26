package com.teamboard.audit.application;

import com.teamboard.audit.domain.AuditEntry;
import com.teamboard.audit.domain.AuditFilter;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Read port of the audit log. */
public interface AuditLogReader {

  /**
   * Entries of {@code orgId} (empty: platform entries) matching {@code filter}, newest first. RLS
   * also restricts the rows to the org bound to the transaction.
   */
  Page<AuditEntry> search(Optional<UUID> orgId, AuditFilter filter, Pageable pageable);
}
