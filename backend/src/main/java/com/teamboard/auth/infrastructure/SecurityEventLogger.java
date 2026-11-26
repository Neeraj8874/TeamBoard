package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.AccountLockedEvent;
import com.teamboard.auth.application.RefreshTokenReuseDetectedEvent;
import com.teamboard.common.audit.SecurityEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Writes every {@link SecurityEvent} to the dedicated {@code teamboard.security} logger, so
 * operators can route it to a SIEM separately from application logs. Reuse and lockouts are
 * warnings: they indicate an attack in progress or a stolen token.
 *
 * <p>Runs synchronously at publication, so failed logins are logged even though their transaction
 * is rolled back. The persistent audit log arrives in Phase 5.
 */
@Component
public class SecurityEventLogger {

  private static final Logger SECURITY_LOG = LoggerFactory.getLogger("teamboard.security");

  @EventListener
  public void onSecurityEvent(SecurityEvent event) {
    if (event instanceof RefreshTokenReuseDetectedEvent || event instanceof AccountLockedEvent) {
      SECURITY_LOG.warn("security_event={} {}", event.action(), event);
      return;
    }
    SECURITY_LOG.info("security_event={} {}", event.action(), event);
  }
}
