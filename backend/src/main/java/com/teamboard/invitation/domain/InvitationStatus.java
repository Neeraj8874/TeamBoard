package com.teamboard.invitation.domain;

/** Where an invitation stands. Only a PENDING invitation can be accepted. */
public enum InvitationStatus {
  PENDING,
  ACCEPTED,
  REVOKED,
  EXPIRED
}
