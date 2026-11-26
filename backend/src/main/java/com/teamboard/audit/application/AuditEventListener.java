package com.teamboard.audit.application;

import com.teamboard.audit.domain.AuditCaller;
import com.teamboard.common.audit.SecurityEvent;
import com.teamboard.common.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Writes every {@link SecurityEvent} to the audit log once the publishing transaction is over.
 *
 * <ul>
 *   <li>Ordinary events: after commit only. A rolled-back role change did not happen and is not
 *       recorded.
 *   <li>Security failures ({@link SecurityEvent#auditedOnRollback()}, e.g. a failed login): after
 *       commit <em>or</em> rollback, so an attack leaves a trace even when the attempt ends in an
 *       exception.
 *   <li>Events published outside a transaction are written immediately ({@code fallbackExecution}).
 * </ul>
 *
 * <p>The entry is written in a new transaction bound to the event's org (or to no org, for platform
 * entries), which is exactly what the {@code audit_log} RLS policies accept. A failed audit write
 * cannot undo the action that already committed; it is logged as an error for operators and the
 * event itself is already in the {@code teamboard.security} log.
 */
@Component
public class AuditEventListener {

  private static final Logger LOG = LoggerFactory.getLogger(AuditEventListener.class);

  private final AuditLogWriter writer;
  private final AuditCallerProvider callers;

  public AuditEventListener(AuditLogWriter writer, AuditCallerProvider callers) {
    this.writer = writer;
    this.callers = callers;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onCommitted(SecurityEvent event) {
    if (!event.auditedOnRollback()) {
      record(event);
    }
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMPLETION, fallbackExecution = true)
  public void onCompleted(SecurityEvent event) {
    if (event.auditedOnRollback()) {
      record(event);
    }
  }

  private void record(SecurityEvent event) {
    AuditCaller caller = callers.current();
    try {
      TenantContext.callAs(event.auditOrgId().orElse(null), () -> writer.record(event, caller));
    } catch (DataAccessException | TransactionException writeFailed) {
      LOG.error("Audit log write failed for action={}", event.action(), writeFailed);
    }
  }
}
