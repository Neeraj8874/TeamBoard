package com.teamboard.audit.application;

import com.teamboard.audit.domain.AuditEntry;

/**
 * Write port of the audit log: append only. There is deliberately no update or delete, here or in
 * any adapter (ArchUnit-enforced), and the database refuses both (V6).
 */
public interface AuditRecorder {

  /** Appends {@code entry}; must run in a transaction bound to the entry's org (or to none). */
  void append(AuditEntry entry);
}
