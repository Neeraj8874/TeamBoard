package com.teamboard.auth.application;

import com.teamboard.common.web.ClientContext;

/**
 * @param email the email as typed (normalised by the service)
 * @param password the password as typed
 * @param client the calling client
 */
public record LoginCommand(String email, String password, ClientContext client) {

  @Override
  public String toString() {
    return "LoginCommand[email=******, password=******, client=" + client + "]";
  }
}
