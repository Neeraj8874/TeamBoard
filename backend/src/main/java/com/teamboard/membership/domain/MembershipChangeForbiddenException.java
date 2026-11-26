package com.teamboard.membership.domain;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/**
 * A role-management rule refused an invitation, role change or removal. The caller holds the
 * permission and can see the member list, so an honest, specific 403 reveals nothing new.
 */
public class MembershipChangeForbiddenException extends DomainException {

  private static final long serialVersionUID = 1L;

  /** The rule that was broken; each has its own problem type for the SPA. */
  public enum Reason {
    OWN_MEMBERSHIP(
        "cannot-change-own-membership", "You cannot change or remove your own membership."),
    OWNER_REQUIRES_TRANSFER(
        "owner-requires-transfer",
        "The OWNER role changes hands only through an ownership transfer."),
    ROLE_NOT_ASSIGNABLE("role-not-assignable", "Your role cannot grant this role."),
    MEMBER_NOT_MANAGEABLE(
        "member-not-manageable", "Your role cannot change or remove this member."),
    NOT_OWNER("not-owner", "Only the current owner can transfer ownership."),
    TRANSFER_TO_SELF(
        "ownership-transfer-to-self", "You already own this organization; choose another member.");

    private final String code;
    private final String message;

    Reason(String code, String message) {
      this.code = code;
      this.message = message;
    }
  }

  private final Reason reason;

  public MembershipChangeForbiddenException(Reason reason) {
    super(reason.code, ErrorCategory.FORBIDDEN, reason.message);
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }
}
