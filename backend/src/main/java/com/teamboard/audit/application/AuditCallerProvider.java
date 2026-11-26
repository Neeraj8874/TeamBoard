package com.teamboard.audit.application;

import com.teamboard.audit.domain.AuditCaller;

/** Port: who is making the current request (implemented over the Spring Security context). */
public interface AuditCallerProvider {

  AuditCaller current();
}
