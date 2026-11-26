package com.teamboard.audit.application;

import com.teamboard.audit.domain.AuditCaller;
import com.teamboard.audit.domain.AuditEntry;
import com.teamboard.common.audit.SecurityEvent;
import com.teamboard.common.id.IdGenerator;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists one audit entry in its own transaction ({@code REQUIRES_NEW}): independent of the
 * business transaction, which has committed or rolled back by the time this runs.
 */
@Service
public class AuditLogWriter {

  private final AuditRecorder recorder;
  private final IdGenerator ids;
  private final Clock clock;

  public AuditLogWriter(AuditRecorder recorder, IdGenerator ids, Clock clock) {
    this.recorder = recorder;
    this.ids = ids;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public AuditEntry record(SecurityEvent event, AuditCaller caller) {
    AuditEntry entry = AuditEntry.of(ids.newId(), event, caller, clock.instant());
    recorder.append(entry);
    return entry;
  }
}
