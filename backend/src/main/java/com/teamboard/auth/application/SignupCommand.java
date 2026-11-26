package com.teamboard.auth.application;

/**
 * @param email the email as typed (normalised by the service)
 * @param password the chosen password
 * @param name display name
 */
public record SignupCommand(String email, String password, String name) {

  @Override
  public String toString() {
    return "SignupCommand[email=******, password=******, name=******]";
  }
}
