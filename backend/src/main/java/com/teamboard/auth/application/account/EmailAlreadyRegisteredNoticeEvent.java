package com.teamboard.auth.application.account;

/**
 * Someone asked to move their account to an address that already has an account. The address owner
 * gets a notice instead of a link, and the requester gets the same answer as for a free address, so
 * the endpoint does not reveal which addresses are registered.
 *
 * @param email the already registered address
 * @param name its owner's greeting name
 */
public record EmailAlreadyRegisteredNoticeEvent(String email, String name) {

  @Override
  public String toString() {
    return "EmailAlreadyRegisteredNoticeEvent[]";
  }
}
