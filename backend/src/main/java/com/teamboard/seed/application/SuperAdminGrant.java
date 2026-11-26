package com.teamboard.seed.application;

/**
 * Port: marks an account as super-admin. The application's own database role cannot write that flag
 * (V6), so the dev-only adapter uses the schema owner's credentials, as a DBA would.
 */
public interface SuperAdminGrant {

  void grant(String email);
}
