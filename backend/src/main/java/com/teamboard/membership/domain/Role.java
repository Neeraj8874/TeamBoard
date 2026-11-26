package com.teamboard.membership.domain;

/** A member's role in one organization. A user may hold a different role in each org. */
public enum Role {
  OWNER,
  ADMIN,
  MEMBER,
  VIEWER
}
