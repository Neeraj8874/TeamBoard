package com.teamboard.common.audit;

import java.util.UUID;

/**
 * The object an audited action was performed on.
 *
 * @param type resource type, e.g. {@code task}, {@code membership}, {@code api_key}
 * @param id its identifier
 */
public record AuditTarget(String type, String id) {

  public static AuditTarget of(String type, UUID id) {
    return new AuditTarget(type, id.toString());
  }
}
