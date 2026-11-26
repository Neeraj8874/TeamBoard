package com.teamboard.auth.api;

import java.util.List;

/**
 * Shown once; only hashes are stored.
 *
 * @param backupCodes ten single-use codes
 */
public record BackupCodesResponse(List<String> backupCodes) {

  public BackupCodesResponse {
    backupCodes = List.copyOf(backupCodes);
  }

  @Override
  public String toString() {
    return "BackupCodesResponse[******]";
  }
}
